"""
nmap_scanner.py - Port/service scanner using nmap subprocess.
Security: strict port allowlist, no shell=True, timeout enforced.
"""
import subprocess
import shlex
import xml.etree.ElementTree as ET
from typing import List, Dict, Any
import logging

logger = logging.getLogger(__name__)

# Allowlisted ports for MVP scanning - intentionally limited
ALLOWED_PORTS = [
    21,   # FTP
    22,   # SSH
    23,   # Telnet
    25,   # SMTP
    53,   # DNS
    80,   # HTTP
    110,  # POP3
    143,  # IMAP
    443,  # HTTPS
    587,  # SMTP submission
    3306, # MySQL
    3389, # RDP
    5432, # PostgreSQL
    6379, # Redis
    8080, # HTTP Alt
    8443, # HTTPS Alt
    27017 # MongoDB
]

NMAP_TIMEOUT = 120  # seconds

# Risky open ports that should generate findings
RISKY_PORTS = {
    21:    {"severity": "HIGH",   "type": "FTP_OPEN",        "msg": "FTP portu açık - bunun yerine SFTP/FTPS kullanın"},
    23:    {"severity": "CRITICAL","type": "TELNET_OPEN",     "msg": "Telnet portu açık - şifrelenmemiş protokol"},
    33:    {"severity": "HIGH",   "type": "MYSQL_EXPOSED",   "msg": "MySQL portu doğrudan internete açık"},
    3306:  {"severity": "HIGH",   "type": "MYSQL_EXPOSED",   "msg": "MySQL portu doğrudan internete açık"},
    3389:  {"severity": "HIGH",   "type": "RDP_EXPOSED",     "msg": "RDP portu açık - kaba kuvvet (brute-force) riski"},
    5432:  {"severity": "HIGH",   "type": "POSTGRES_EXPOSED","msg": "PostgreSQL portu doğrudan açık"},
    6379:  {"severity": "CRITICAL","type": "REDIS_EXPOSED",  "msg": "Redis portu açık - genellikle parolasızdır"},
    27017: {"severity": "CRITICAL","type": "MONGODB_EXPOSED","msg": "MongoDB portu açık - genellikle parolasızdır"},
}


def scan_ports(hostname: str) -> Dict[str, Any]:
    """
    Runs nmap against the allowlisted ports on the given hostname.
    Returns a dict with 'ports' (list of port info) and 'findings'.
    """
    ports_result = []
    findings = []

    # Build port string from allowlist
    port_arg = ",".join(str(p) for p in ALLOWED_PORTS)

    # Build nmap command - NO shell=True, strict args
    cmd = [
        "nmap",
        "-sV",          # Service version detection
        "--open",       # Only show open ports
        "-p", port_arg,
        "--host-timeout", f"{NMAP_TIMEOUT}s",
        "--script-timeout", "30s",
        "-oX", "-",     # XML output to stdout
        "--", hostname  # -- prevents hostname from being interpreted as flag
    ]

    logger.info(f"Running nmap: {' '.join(shlex.quote(a) for a in cmd)}")

    try:
        result = subprocess.run(
            cmd,
            capture_output=True,
            text=True,
            timeout=NMAP_TIMEOUT + 30,
            # No shell=True - prevents shell injection
        )

        if result.returncode != 0 and result.returncode != 1:
            logger.warning(f"nmap exited with code {result.returncode}: {result.stderr}")
            return {"ports": [], "findings": [{
                "severity": "LOW",
                "finding_type": "NMAP_ERROR",
                "title": "Port taraması sırasında bir hata oluştu",
                "evidence": result.stderr[:500] if result.stderr else "Bilinmeyen hata",
                "recommendation": "Nmap kurulumunu ve ağ bağlantısını kontrol edin."
            }]}

        # Parse XML output
        ports_result, port_findings = parse_nmap_xml(result.stdout, hostname)
        findings.extend(port_findings)

    except subprocess.TimeoutExpired:
        logger.error(f"nmap timed out for {hostname}")
        findings.append({
            "severity": "LOW",
            "finding_type": "NMAP_TIMEOUT",
            "title": "Port taraması zaman aşımına uğradı",
            "evidence": f"Nmap {hostname} için {NMAP_TIMEOUT}sn zaman aşımı süresini aştı",
            "recommendation": "Tarama eksik kalmış olabilir. Ağ bağlantısını kontrol edin."
        })
    except FileNotFoundError:
        logger.error("nmap binary not found")
        findings.append({
            "severity": "LOW",
            "finding_type": "NMAP_NOT_INSTALLED",
            "title": "Nmap mevcut değil",
            "evidence": "PATH içinde nmap dosyası bulunamadı",
            "recommendation": "Tarayıcı (worker) üzerine nmap kurun."
        })
    except Exception as e:
        logger.error(f"nmap scan error: {e}")
        findings.append({
            "severity": "LOW",
            "finding_type": "NMAP_SCAN_ERROR",
            "title": "Port tarama hatası",
            "evidence": str(e)[:500],
            "recommendation": "Nmap kurulumunu gözden geçirin."
        })

    return {"ports": ports_result, "findings": findings}


def parse_nmap_xml(xml_output: str, hostname: str) -> tuple:
    """Parse nmap XML and return (ports_list, findings_list)"""
    ports = []
    findings = []

    if not xml_output.strip():
        return ports, findings

    try:
        root = ET.fromstring(xml_output)
    except ET.ParseError as e:
        logger.warning(f"Failed to parse nmap XML: {e}")
        return ports, findings

    for host in root.findall(".//host"):
        for port_el in host.findall(".//port"):
            port_num = int(port_el.get("portid", 0))
            protocol = port_el.get("protocol", "tcp")

            state_el = port_el.find("state")
            state = state_el.get("state", "unknown") if state_el is not None else "unknown"

            if state != "open":
                continue

            service_el = port_el.find("service")
            service_name = ""
            banner = ""
            if service_el is not None:
                service_name = service_el.get("name", "")
                product = service_el.get("product", "")
                version = service_el.get("version", "")
                if product:
                    banner = f"{product} {version}".strip()

            ports.append({
                "port": port_num,
                "protocol": protocol,
                "service": service_name,
                "banner": banner,
                "state": state
            })

            # Generate findings for risky ports
            if port_num in RISKY_PORTS:
                risk = RISKY_PORTS[port_num]
                findings.append({
                    "severity": risk["severity"],
                    "finding_type": risk["type"],
                    "title": f"Riskli port {port_num} açık: {risk['msg']}",
                    "evidence": f"Port {port_num}/{protocol} açık, servis: {service_name or 'bilinmiyor'}, banner: {banner or 'N/A'}",
                    "recommendation": f"İhtiyaç duyulmuyorsa {port_num} portunu kapatın veya güvenlik duvarı ile erişimi kısıtlayın."
                })

    return ports, findings
