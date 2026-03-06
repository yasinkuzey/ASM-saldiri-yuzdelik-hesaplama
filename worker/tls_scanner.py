"""
tls_scanner.py - TLS/SSL certificate checker.
"""
import ssl
import socket
import datetime
from typing import List, Dict, Any

TIMEOUT = 10


def scan_tls(hostname: str) -> List[Dict[str, Any]]:
    """
    Checks TLS certificate for expiry, validity, and basic configuration.
    Returns a list of findings.
    """
    findings = []

    try:
        context = ssl.create_default_context()
        with socket.create_connection((hostname, 443), timeout=TIMEOUT) as sock:
            with context.wrap_socket(sock, server_hostname=hostname) as ssock:
                cert = ssock.getpeercert()
                protocol = ssock.version()
                cipher = ssock.cipher()

                # Check expiry
                expire_str = cert.get("notAfter")
                if expire_str:
                    expire_date = datetime.datetime.strptime(expire_str, "%b %d %H:%M:%S %Y %Z")
                    days_until_expiry = (expire_date - datetime.datetime.utcnow()).days

                    if days_until_expiry < 0:
                        findings.append({
                            "severity": "CRITICAL",
                            "finding_type": "CERT_EXPIRED",
                            "title": "TLS sertifikasının süresi dolmuş",
                            "evidence": f"Sertifika bitiş tarihi: {expire_str} ({abs(days_until_expiry)} gün önce)",
                            "recommendation": "TLS sertifikasını hemen yenileyin."
                        })
                    elif days_until_expiry < 14:
                        findings.append({
                            "severity": "CRITICAL",
                            "finding_type": "CERT_EXPIRING_CRITICAL",
                            "title": f"TLS sertifikasının süresi {days_until_expiry} gün içinde doluyor",
                            "evidence": f"Sertifika bitişi: {expire_str}",
                            "recommendation": "TLS sertifikasını hemen yenileyin (14 günden az süre kaldı)."
                        })
                    elif days_until_expiry < 30:
                        findings.append({
                            "severity": "HIGH",
                            "finding_type": "CERT_EXPIRING_SOON",
                            "title": f"TLS sertifikasının süresi {days_until_expiry} gün içinde doluyor",
                            "evidence": f"Sertifika bitişi: {expire_str}",
                            "recommendation": "TLS sertifikasını yakında yenileyin (30 günden az süre kaldı)."
                        })
                    elif days_until_expiry < 60:
                        findings.append({
                            "severity": "MEDIUM",
                            "finding_type": "CERT_EXPIRING_WARNING",
                            "title": f"TLS sertifikasının süresi {days_until_expiry} gün içinde doluyor",
                            "evidence": f"Sertifika bitişi: {expire_str}",
                            "recommendation": "TLS sertifika yenilemesini planlayın (60 günden az süre kaldı)."
                        })

                # Check protocol version
                if protocol in ("SSLv2", "SSLv3", "TLSv1", "TLSv1.1"):
                    findings.append({
                        "severity": "HIGH",
                        "finding_type": "WEAK_TLS_PROTOCOL",
                        "title": f"Eski TLS protokolü kullanımda: {protocol}",
                        "evidence": f"Sunucu protokolü: {protocol}",
                        "recommendation": "TLS 1.0 ve 1.1'i devre dışı bırakın. Minimum TLS 1.2 kullanın, tercihen TLS 1.3'e geçin."
                    })

                # Check cipher
                if cipher:
                    cipher_name = cipher[0] if cipher else ""
                    if any(weak in cipher_name.upper() for weak in ["RC4", "DES", "3DES", "MD5", "NULL", "EXPORT", "ANON"]):
                        findings.append({
                            "severity": "HIGH",
                            "finding_type": "WEAK_CIPHER_SUITE",
                            "title": f"Zayıf şifreleme süiti: {cipher_name}",
                            "evidence": f"Anlaşılan şifreleme: {cipher_name}",
                            "recommendation": "Zayıf şifreleme süitlerini devre dışı bırakın. ECDHE+AESGCM veya CHACHA20 ile SHA256+ kullanın."
                        })

                # Check subject alt names
                san = cert.get("subjectAltName", [])
                if not san:
                    findings.append({
                        "severity": "LOW",
                        "finding_type": "MISSING_SAN",
                        "title": "Sertifikada Konu Alternatif Adları (SAN) eksik",
                        "evidence": "Sertifikada SAN uzantısı bulunamadı",
                        "recommendation": "SAN uzantısına sahip modern sertifikalar kullanın."
                    })

                # Check if cert covers the hostname
                san_values = [v for _, v in san]
                if hostname not in san_values and f"*.{'.'.join(hostname.split('.')[1:])}" not in san_values:
                    findings.append({
                        "severity": "MEDIUM",
                        "finding_type": "CERT_HOSTNAME_MISMATCH",
                        "title": "Sertifika bu alan adını kapsamıyor olabilir",
                        "evidence": f"Alan Adı: {hostname}, SAN'lar: {san_values[:5]}",
                        "recommendation": "Sertifikanın doğru alan adını kapsadığından emin olun."
                    })

    except ssl.SSLCertVerificationError as e:
        findings.append({
            "severity": "CRITICAL",
            "finding_type": "CERT_VERIFICATION_FAILED",
            "title": "TLS sertifika doğrulaması başarısız oldu",
            "evidence": str(e),
            "recommendation": "Tanınmış bir CA'dan geçerli ve güvenilir bir TLS sertifikası yükleyin."
        })
    except ssl.SSLError as e:
        findings.append({
            "severity": "HIGH",
            "finding_type": "TLS_ERROR",
            "title": "TLS/SSL hatası",
            "evidence": str(e),
            "recommendation": "Sunucudaki TLS yapılandırmasını gözden geçirin."
        })
    except ConnectionRefusedError:
        findings.append({
            "severity": "MEDIUM",
            "finding_type": "PORT_443_CLOSED",
            "title": "Port 443 (HTTPS) açık değil",
            "evidence": f"{hostname}:443 bağlantısı reddedildi",
            "recommendation": "Port 443'ü açarak ve TLS yapılandırarak HTTPS'i etkinleştirin."
        })
    except socket.timeout:
        findings.append({
            "severity": "MEDIUM",
            "finding_type": "TLS_TIMEOUT",
            "title": "TLS bağlantısı zaman aşımına uğradı",
            "evidence": f"{hostname}:443 bağlantısında zaman aşımı",
            "recommendation": "Sunucu kullanılabilirliğini ve güvenlik duvarı kurallarını kontrol edin."
        })
    except Exception as e:
        findings.append({
            "severity": "LOW",
            "finding_type": "TLS_SCAN_ERROR",
            "title": "TLS taraması tamamlanamadı",
            "evidence": str(e),
            "recommendation": "TLS yapılandırmasını manuel olarak doğrulayın."
        })

    return findings
