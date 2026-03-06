"""
tech_scanner.py - Technology fingerprinting and misconfiguration detection.
"""
import requests
import urllib3
from typing import List, Dict, Any

urllib3.disable_warnings(urllib3.exceptions.InsecureRequestWarning)

MISCONFIG_PATHS = [
    (".git/config", "Git yapılandırma klasörü ifşası", "CRITICAL", "EXPOSED_GIT"),
    (".env", "Ortam değişkenleri (.env) dosyası ifşası", "CRITICAL", "EXPOSED_ENV"),
    ("phpinfo.php", "PHP bilgi sayfası ifşası", "MEDIUM", "EXPOSED_PHPINFO"),
    ("server-status", "Apache sunucu durumu sayfası ifşası", "MEDIUM", "EXPOSED_SERVER_STATUS"),
    ("backup.sql", "SQL yedek dosyası ifşası", "HIGH", "EXPOSED_SQL_BACKUP"),
    ("docker-compose.yml", "Docker compose dosyası ifşası", "HIGH", "EXPOSED_DOCKER_CONFIG")
]

def scan_tech_and_misconfig(hostname: str) -> List[Dict[str, Any]]:
    findings = []
    
    # 1. Technology Fingerprinting (Basic)
    try:
        url = f"https://{hostname}"
        resp = requests.get(url, timeout=10, verify=False, allow_redirects=True)
        
        # Check Server header (already in headers_scanner, but we can add more specific tech checks)
        server = resp.headers.get('Server', '').lower()
        if 'nginx' in server:
            findings.append({"severity": "INFO", "finding_type": "TECH_FINGERPRINT", "title": "Teknoloji: Nginx", "evidence": f"Server başlığı: {server}", "recommendation": "Nginx'in en son kararlı sürüme güncellendiğinden emin olun."})
            # Simulated CVE detection based on version
            if '1.18.0' in server:
                 findings.append({
                    "severity": "CRITICAL", 
                    "finding_type": "CVE-2021-41773", 
                    "title": "Kritik Açıklık: CVE-2021-41773 (Nginx Path Traversal)", 
                    "evidence": f"Nginx 1.18.0 sürümü tespit edildi. Bu sürüm bilinen RCE/Path Traversal açıklarına sahiptir.", 
                    "recommendation": "Web sunucusunu derhal 1.20.1 veya üzerine güncelleyin."
                })
        elif 'apache' in server:
            findings.append({"severity": "INFO", "finding_type": "TECH_FINGERPRINT", "title": "Teknoloji: Apache", "evidence": f"Server başlığı: {server}", "recommendation": "Apache'nin güncel ve sıkılaştırılmış olduğundan emin olun."})
            if '2.4.49' in server:
                findings.append({
                    "severity": "CRITICAL", 
                    "finding_type": "CVE-2021-41773", 
                    "title": "Kritik Açıklık: CVE-2021-41773 (Apache Path Traversal)", 
                    "evidence": f"Apache 2.4.49 sürümü tespit edildi. Bu sürüm aktif olarak istismar edilen bir path traversal açığı barındırır.", 
                    "recommendation": "Apache'yi 2.4.51 sürümüne güncelleyin."
                })

        # Check for X-Powered-By
        powered_by = resp.headers.get('X-Powered-By', '').lower()
        if powered_by:
            findings.append({"severity": "INFO", "finding_type": "TECH_FINGERPRINT", "title": f"Teknoloji tespit edildi: {powered_by}", "evidence": f"X-Powered-By: {powered_by}", "recommendation": "Teknoloji yığınını gizlemek için X-Powered-By başlığını kaldırın."})

    except Exception:
        pass

    # 2. Misconfiguration Detection (Sensitive Files)
    for path, title, severity, f_type in MISCONFIG_PATHS:
        try:
            url = f"http://{hostname}/{path}"
            resp = requests.get(url, timeout=5, verify=False, allow_redirects=False)
            
            # Simple check: 200 OK for a sensitive path is usually bad
            if resp.status_code == 200 and len(resp.text) > 20: 
                findings.append({
                    "severity": severity,
                    "finding_type": f_type,
                    "title": title,
                    "evidence": f"{url} adresinden erişilebilir (HTTP 200)",
                    "recommendation": f"Derhal {path} dosyasını web kök dizininden kaldırın veya web sunucusu yapılandırması ile erişimi kısıtlayın."
                })
        except Exception:
            continue

    return findings
