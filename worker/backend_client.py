"""
backend_client.py - Sends scan results back to backend internal API.
Includes:
1. NormalizeLayer for DTO mapping (snake_case to camelCase)
2. Retry logic with exponential backoff
3. Proper error handling and logging
"""
import os
import time
import logging
import requests
from typing import List, Dict, Any, Callable
from functools import wraps

logger = logging.getLogger(__name__)

BACKEND_URL = os.environ.get("BACKEND_INTERNAL_URL", "http://localhost:8080")
INTERNAL_TOKEN = os.environ.get("INTERNAL_API_TOKEN", "changeme_super_secret_token")
TIMEOUT = 15
MAX_RETRIES = 5
BACKOFF_FACTOR = 2

# Headers with security token
HEADERS = {
    "Content-Type": "application/json",
    "X-Internal-Token": INTERNAL_TOKEN
}

def with_retries(f: Callable):
    """Decorator to add retry logic with exponential backoff."""
    @wraps(f)
    def wrapper(*args, **kwargs):
        last_exception = None
        for attempt in range(MAX_RETRIES):
            try:
                return f(*args, **kwargs)
            except requests.exceptions.HTTPError as e:
                # Don't retry on 4xx Client Errors (except 429)
                if 400 <= e.response.status_code < 500 and e.response.status_code != 429:
                    logger.error(f"Client error ({e.response.status_code}): {e.response.text}")
                    raise
                last_exception = e
            except (requests.exceptions.ConnectionError, requests.exceptions.Timeout) as e:
                last_exception = e
            
            wait_time = BACKOFF_FACTOR ** attempt
            logger.warning(f"Attempt {attempt + 1}/{MAX_RETRIES} failed for {f.__name__}: {last_exception}. Retrying in {wait_time}s...")
            time.sleep(wait_time)
            
        logger.error(f"All {MAX_RETRIES} attempts failed for {f.__name__}")
        raise last_exception
    return wrapper

class NormalizeLayer:
    """Handles mapping between Pythonic (snake_case) and Java (camelCase) DTOs."""
    
    @staticmethod
    def to_finding_dto(finding: Dict[str, Any]) -> Dict[str, Any]:
        """Maps worker finding dict to AddFindingRequest DTO."""
        return {
            "severity": finding.get("severity", "LOW"),
            "findingType": finding.get("finding_type", "UNKNOWN"),
            "title": finding.get("title", "No Title"),
            "evidence": finding.get("evidence", ""),
            "recommendation": finding.get("recommendation", "")
        }

    @staticmethod
    def to_port_dto(port: Dict[str, Any]) -> Dict[str, Any]:
        """Maps worker port dict to AddPortRequest DTO."""
        return {
            "port": port.get("port"),
            "protocol": port.get("protocol", "tcp"),
            "service": port.get("service", "unknown"),
            "banner": port.get("banner", ""),
            "state": port.get("state", "open")
        }

@with_retries
def update_scan_status(scan_id: int, status: str, error: str = None):
    """Update scan status with retry logic."""
    url = f"{BACKEND_URL}/internal/scans/{scan_id}/status"
    payload = {"status": status}
    if error:
        payload["error"] = error[:4000]  # Increased limit for professional logs

    resp = requests.post(url, json=payload, headers=HEADERS, timeout=TIMEOUT)
    resp.raise_for_status()
    logger.info(f"Successfully updated scan {scan_id} status to {status}")

@with_retries
def post_findings(scan_id: int, raw_findings: List[Dict[str, Any]]):
    """Normalize and post findings with retry logic."""
    if not raw_findings:
        return

    findings = [NormalizeLayer.to_finding_dto(f) for f in raw_findings]
    url = f"{BACKEND_URL}/internal/scans/{scan_id}/findings"
    
    resp = requests.post(url, json=findings, headers=HEADERS, timeout=TIMEOUT)
    resp.raise_for_status()
    logger.info(f"Successfully posted {len(findings)} normalized findings for scan {scan_id}")

@with_retries
def post_ports(scan_id: int, raw_ports: List[Dict[str, Any]]):
    """Normalize and post ports with retry logic."""
    if not raw_ports:
        return

    ports = [NormalizeLayer.to_port_dto(p) for p in raw_ports]
    url = f"{BACKEND_URL}/internal/scans/{scan_id}/ports"
    
    resp = requests.post(url, json=ports, headers=HEADERS, timeout=TIMEOUT)
    resp.raise_for_status()
    logger.info(f"Successfully posted {len(ports)} normalized ports for scan {scan_id}")
