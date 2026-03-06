"""
worker.py - Main Redis queue consumer and scan orchestrator.

Flow:
1. BLPOP from asm:scan_queue (blocking)
2. SSRF validate hostname
3. Update scan status -> RUNNING
4. Run headers/TLS/nmap scanners
5. POST findings and ports to backend
6. Update scan status -> DONE or FAILED
"""
import os
import sys
import time
import logging
import redis
import requests

from ssrf_guard import resolve_and_validate, SsrfError, validate_hostname_format
from headers_scanner import scan_headers
from tls_scanner import scan_tls
from nmap_scanner import scan_ports
from dns_scanner import scan_dns
from subdomain_scanner import scan_subdomains
from tech_scanner import scan_tech_and_misconfig
import backend_client

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S",
    handlers=[logging.StreamHandler(sys.stdout)]
)
logger = logging.getLogger("worker")

REDIS_HOST = os.environ.get("REDIS_HOST", "localhost")
REDIS_PORT = int(os.environ.get("REDIS_PORT", "6379"))
QUEUE_KEY = "asm:scan_queue"
BACKEND_URL = os.environ.get("BACKEND_INTERNAL_URL", "http://localhost:8080")
INTERNAL_TOKEN = os.environ.get("INTERNAL_API_TOKEN", "changeme_super_secret_token")


def get_scan_info(scan_id: int) -> dict:
    """Fetch scan details from backend with retries."""
    url = f"{BACKEND_URL}/api/scans/{scan_id}"
    for i in range(5):
        try:
            resp = requests.get(url, timeout=10)
            if resp.status_code == 200:
                return resp.json()
            logger.warning(f"Scan {scan_id} not found (Attempt {i+1}/5). Waiting for DB commit...")
        except Exception as e:
            logger.warning(f"Error fetching scan {scan_id} (Attempt {i+1}/5): {e}")
        time.sleep(1)
    
    # Final attempt with raise_for_status
    resp = requests.get(url, timeout=10)
    resp.raise_for_status()
    return resp.json()


def process_scan(scan_id: int):
    logger.info(f"Processing scan {scan_id}")

    try:
        # Fetch scan info to get hostname
        scan_info = get_scan_info(scan_id)
        hostname = scan_info.get("hostname", "")

        if not hostname:
            raise ValueError(f"No hostname found for scan {scan_id}")

        # ---- SSRF VALIDATION (critical security step) ----
        logger.info(f"SSRF validation for hostname: {hostname}")
        hostname = validate_hostname_format(hostname)
        safe_ips = resolve_and_validate(hostname)
        logger.info(f"SSRF check passed. Hostname {hostname} resolves to: {safe_ips}")

        # Update status -> RUNNING
        backend_client.update_scan_status(scan_id, "RUNNING")

        all_findings = []

        # ---- HEADERS SCAN ----
        logger.info(f"Starting headers scan for {hostname}")
        try:
            header_findings = scan_headers(hostname)
            all_findings.extend(header_findings)
            logger.info(f"Headers scan: {len(header_findings)} findings")
        except Exception as e:
            logger.error(f"Headers scan failed: {e}")
            all_findings.append({
                "severity": "LOW",
                "finding_type": "HEADERS_SCAN_ERROR",
                "title": "HTTP headers scan encountered an error",
                "evidence": str(e)[:500],
                "recommendation": "Manually review HTTP security headers."
            })

        # ---- TLS SCAN ----
        logger.info(f"Starting TLS scan for {hostname}")
        try:
            tls_findings = scan_tls(hostname)
            all_findings.extend(tls_findings)
            logger.info(f"TLS scan: {len(tls_findings)} findings")
        except Exception as e:
            logger.error(f"TLS scan failed: {e}")
            all_findings.append({
                "severity": "LOW",
                "finding_type": "TLS_SCAN_ERROR",
                "title": "TLS scan encountered an error",
                "evidence": str(e)[:500],
                "recommendation": "Manually verify TLS/SSL configuration."
            })

        # ---- NMAP SCAN ----
        logger.info(f"Starting port scan for {hostname}")
        try:
            nmap_result = scan_ports(hostname)
            all_findings.extend(nmap_result["findings"])
            open_ports = nmap_result["ports"]
            logger.info(f"Port scan: {len(open_ports)} ports, {len(nmap_result['findings'])} findings")
        except Exception as e:
            logger.error(f"Port scan failed: {e}")
            open_ports = []
            all_findings.append({
                "severity": "LOW",
                "finding_type": "PORT_SCAN_ERROR",
                "title": "Port scan encountered an error",
                "evidence": str(e)[:500],
                "recommendation": "Manually verify open ports."
            })

        # ---- DNS SCAN ----
        logger.info(f"Starting DNS scan for {hostname}")
        try:
            dns_findings = scan_dns(hostname)
            all_findings.extend(dns_findings)
            logger.info(f"DNS scan: {len(dns_findings)} findings")
        except Exception as e:
            logger.error(f"DNS scan failed: {e}")

        # ---- SUBDOMAIN SCAN ----
        logger.info(f"Starting subdomain scan for {hostname}")
        try:
            subdomain_findings = scan_subdomains(hostname)
            all_findings.extend(subdomain_findings)
            logger.info(f"Subdomain scan: {len(subdomain_findings)} findings")
        except Exception as e:
            logger.error(f"Subdomain scan failed: {e}")

        # ---- TECH & MISCONFIG SCAN ----
        logger.info(f"Starting tech & misconfig scan for {hostname}")
        try:
            tech_findings = scan_tech_and_misconfig(hostname)
            all_findings.extend(tech_findings)
            logger.info(f"Tech & Misconfig scan: {len(tech_findings)} findings")
        except Exception as e:
            logger.error(f"Tech & Misconfig scan failed: {e}")

        # ---- POST RESULTS ----
        if all_findings:
            backend_client.post_findings(scan_id, all_findings)

        if open_ports:
            backend_client.post_ports(scan_id, open_ports)

        # Mark done
        backend_client.update_scan_status(scan_id, "DONE")
        logger.info(f"Scan {scan_id} completed: {len(all_findings)} findings, {len(open_ports)} ports")

    except SsrfError as e:
        error_msg = f"SSRF Protection: {str(e)}"
        logger.error(f"Scan {scan_id} blocked: {error_msg}")
        backend_client.update_scan_status(scan_id, "FAILED", error_msg)

    except Exception as e:
        error_type = type(e).__name__
        error_detail = str(e)
        full_error = f"[{error_type}] {error_detail}"
        logger.error(f"Scan {scan_id} failed with {full_error}", exc_info=True)
        try:
            backend_client.update_scan_status(scan_id, "FAILED", full_error[:4000])
        except Exception as update_err:
            logger.critical(f"Critical: Could not even update scan status to FAILED for {scan_id}: {update_err}")


def main():
    logger.info(f"Worker starting. Connecting to Redis {REDIS_HOST}:{REDIS_PORT}")

    # Retry Redis connection with backoff
    r = None
    for attempt in range(10):
        try:
            r = redis.Redis(host=REDIS_HOST, port=REDIS_PORT, decode_responses=True)
            r.ping()
            logger.info("Connected to Redis successfully")
            break
        except redis.exceptions.ConnectionError as e:
            wait = min(2 ** attempt, 30)
            logger.warning(f"Redis connection failed (attempt {attempt+1}/10): {e}. Retrying in {wait}s...")
            time.sleep(wait)
    else:
        logger.error("Could not connect to Redis after 10 attempts. Exiting.")
        sys.exit(1)

    logger.info(f"Waiting for scan jobs on queue '{QUEUE_KEY}'...")

    while True:
        try:
            # BLPOP blocks up to 5 seconds
            item = r.blpop(QUEUE_KEY, timeout=5)
            if item is None:
                continue

            _, scan_id_str = item
            logger.info(f"Received scan job: {scan_id_str}")

            try:
                scan_id = int(scan_id_str)
            except ValueError:
                logger.error(f"Invalid scan ID received: {scan_id_str}")
                continue

            process_scan(scan_id)

        except redis.exceptions.ConnectionError as e:
            logger.error(f"Redis connection lost: {e}. Reconnecting...")
            time.sleep(5)
            try:
                r = redis.Redis(host=REDIS_HOST, port=REDIS_PORT, decode_responses=True)
                r.ping()
            except Exception:
                pass
        except KeyboardInterrupt:
            logger.info("Worker shutting down")
            break
        except Exception as e:
            logger.error(f"Unexpected worker error: {e}", exc_info=True)
            time.sleep(2)


if __name__ == "__main__":
    main()
