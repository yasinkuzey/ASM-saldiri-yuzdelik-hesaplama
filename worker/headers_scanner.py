"""
headers_scanner.py - HTTP Security Headers checker.
"""
import requests
import urllib3
from typing import List, Dict, Any

urllib3.disable_warnings(urllib3.exceptions.InsecureRequestWarning)

TIMEOUT = 10  # seconds

SECURITY_HEADERS = {
    "Strict-Transport-Security": {
        "severity": "HIGH",
        "finding_type": "MISSING_HSTS",
        "title": "HTTP Strict Transport Security (HSTS) başlığı eksik",
        "recommendation": "'Strict-Transport-Security: max-age=31536000; includeSubDomains; preload' başlığını ekleyin."
    },
    "Content-Security-Policy": {
        "severity": "MEDIUM",
        "finding_type": "MISSING_CSP",
        "title": "Content-Security-Policy (CSP) başlığı eksik",
        "recommendation": "XSS ve enjeksiyon saldırılarını önlemek için bir Content-Security-Policy başlığı uygulayın."
    },
    "X-Frame-Options": {
        "severity": "MEDIUM",
        "finding_type": "MISSING_X_FRAME_OPTIONS",
        "title": "X-Frame-Options başlığı eksik",
        "recommendation": "Clickjacking saldırılarını önlemek için 'X-Frame-Options: DENY' veya 'SAMEORIGIN' başlığını ekleyin."
    },
    "X-Content-Type-Options": {
        "severity": "LOW",
        "finding_type": "MISSING_X_CONTENT_TYPE_OPTIONS",
        "title": "X-Content-Type-Options başlığı eksik",
        "recommendation": "MIME tipi koklamayı (sniffing) önlemek için 'X-Content-Type-Options: nosniff' başlığını ekleyin."
    },
    "Referrer-Policy": {
        "severity": "LOW",
        "finding_type": "MISSING_REFERRER_POLICY",
        "title": "Referrer-Policy başlığı eksik",
        "recommendation": "Yönlendirme bilgilerini kontrol etmek için 'Referrer-Policy: strict-origin-when-cross-origin' başlığını ekleyin."
    },
    "Permissions-Policy": {
        "severity": "LOW",
        "finding_type": "MISSING_PERMISSIONS_POLICY",
        "title": "Permissions-Policy başlığı eksik",
        "recommendation": "Tarayıcı özellik izinlerini kontrol etmek için bir Permissions-Policy başlığı ekleyin."
    },
}

INSECURE_HEADERS = {
    "Server": {
        "severity": "LOW",
        "finding_type": "SERVER_HEADER_EXPOSED",
        "title": "Server başlığı sürüm bilgilerini ifşa ediyor",
        "recommendation": "Bilgi ifşasını azaltmak için Server başlığını kaldırın veya gizleyin."
    },
    "X-Powered-By": {
        "severity": "LOW",
        "finding_type": "X_POWERED_BY_EXPOSED",
        "title": "X-Powered-By başlığı teknoloji yığınını ifşa ediyor",
        "recommendation": "Bilgi ifşasını azaltmak için X-Powered-By başlığını kaldırın."
    },
    "X-AspNet-Version": {
        "severity": "LOW",
        "finding_type": "ASPNET_VERSION_EXPOSED",
        "title": "X-AspNet-Version başlığı .NET sürümünü ifşa ediyor",
        "recommendation": "web.config dosyasında X-AspNetMvc-Version ve X-AspNet-Version başlıklarını devre dışı bırakın."
    },
}


DEFAULT_HEADERS = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36",
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
    "Accept-Language": "en-US,en;q=0.5",
    "Connection": "keep-alive",
    "Upgrade-Insecure-Requests": "1"
}

def scan_headers(hostname: str) -> List[Dict[str, Any]]:
    """
    Scans HTTP security headers for the given hostname.
    Returns a list of findings.
    """
    findings = []
    responses = {}

    # Try HTTPS first, then HTTP
    for scheme in ["https", "http"]:
        url = f"{scheme}://{hostname}"
        for attempt in range(3):
            try:
                resp = requests.get(
                    url,
                    timeout=TIMEOUT,
                    allow_redirects=True,
                    verify=False,  # TLS is checked separately
                    headers=DEFAULT_HEADERS,
                    max_redirects=5
                )
                responses[scheme] = resp
                break # Success on this scheme
            except (requests.exceptions.ConnectionError, requests.exceptions.Timeout, requests.exceptions.TooManyRedirects) as e:
                if attempt == 2: # Last attempt failed
                    logger.warning(f"All {attempt+1} attempts failed for {url}: {e}")
                continue # Retry
            except Exception as e:
                logger.error(f"Unexpected error for {url}: {e}")
                break # No point in retrying unexpected errors

    # Check if HTTP redirects to HTTPS
    if "http" in responses and "https" in responses:
        http_resp = responses["http"]
        if not (http_resp.history and http_resp.url.startswith("https://")):
            findings.append({
                "severity": "MEDIUM",
                "finding_type": "NO_HTTPS_REDIRECT",
                "title": "HTTP does not redirect to HTTPS",
                "evidence": f"HTTP request final URL: {http_resp.url}",
                "recommendation": "Configure HTTP to redirect all traffic to HTTPS (301)."
            })
    elif "http" in responses and "https" not in responses:
        findings.append({
            "severity": "HIGH",
            "finding_type": "NO_HTTPS",
            "title": "HTTPS not available",
            "evidence": f"Could not connect to https://{hostname}",
            "recommendation": "Enable HTTPS with a valid TLS certificate."
        })

    # Use the HTTPS response for header checks, or HTTP as fallback
    check_resp = responses.get("https") or responses.get("http")
    if check_resp is None:
        findings.append({
            "severity": "CRITICAL",
            "finding_type": "HOST_UNREACHABLE",
            "title": "Host is unreachable on HTTP/HTTPS",
            "evidence": f"Could not connect to {hostname} on port 80 or 443",
            "recommendation": "Verify the domain is live and accessible."
        })
        return findings

    resp_headers = {k.title(): v for k, v in check_resp.headers.items()}

    # Check for missing security headers
    for header_name, info in SECURITY_HEADERS.items():
        if header_name.title() not in resp_headers:
            findings.append({
                "severity": info["severity"],
                "finding_type": info["finding_type"],
                "title": info["title"],
                "evidence": f"Header '{header_name}' not found in response from {check_resp.url}",
                "recommendation": info["recommendation"]
            })

    # Check for information-disclosing headers
    for header_name, info in INSECURE_HEADERS.items():
        if header_name.title() in resp_headers:
            value = resp_headers[header_name.title()]
            findings.append({
                "severity": info["severity"],
                "finding_type": info["finding_type"],
                "title": info["title"],
                "evidence": f"Header '{header_name}: {value}'",
                "recommendation": info["recommendation"]
            })

    # Check HSTS quality if present
    hsts = resp_headers.get("Strict-Transport-Security")
    if hsts:
        if "max-age" not in hsts.lower():
            findings.append({
                "severity": "MEDIUM",
                "finding_type": "WEAK_HSTS",
                "title": "HSTS header is present but missing max-age",
                "evidence": f"HSTS value: {hsts}",
                "recommendation": "Set max-age to at least 31536000 (1 year)."
            })
        else:
            try:
                max_age = int([p for p in hsts.split(";") if "max-age" in p][0].split("=")[1].strip())
                if max_age < 31536000:
                    findings.append({
                        "severity": "LOW",
                        "finding_type": "WEAK_HSTS_MAX_AGE",
                        "title": "HSTS max-age is less than 1 year",
                        "evidence": f"max-age={max_age} (recommended: 31536000)",
                        "recommendation": "Increase HSTS max-age to at least 31536000 seconds."
                    })
            except (IndexError, ValueError):
                pass

    return findings
