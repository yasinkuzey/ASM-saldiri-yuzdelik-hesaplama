"""
dns_scanner.py - DNS record analyzer for security misconfigurations.
"""
import dns.resolver
from typing import List, Dict, Any

import time
import logging

logger = logging.getLogger(__name__)

def resolve_dns(hostname: str, qtype: str, retries: int = 3) -> List[Any]:
    for i in range(retries):
        try:
            return list(dns.resolver.resolve(hostname, qtype))
        except (dns.resolver.NoAnswer, dns.resolver.NXDOMAIN):
            return [] # Definitely doesn't exist
        except Exception as e:
            if i < retries - 1:
                logger.warning(f"DNS resolve error for {hostname} ({qtype}), attempt {i+1}: {e}")
                time.sleep(1)
            else:
                raise e
    return []

def scan_dns(hostname: str) -> List[Dict[str, Any]]:
    findings = []
    
    # 1. Check for SPF record
    try:
        answers = resolve_dns(hostname, 'TXT')
        spf_found = False
        for rdata in answers:
            if 'v=spf1' in str(rdata):
                spf_found = True
                break
        
        if not spf_found:
            findings.append({
                "severity": "MEDIUM",
                "finding_type": "MISSING_SPF",
                "title": "SPF Kaydı Eksik",
                "evidence": f"{hostname} için SPF (v=spf1) kaydı bulunamadı",
                "recommendation": "E-posta sahteciliğini (spoofing) önlemek için DNS'inize bir SPF kaydı ekleyin."
            })
    except Exception as e:
        logger.error(f"Failed to scan SPF for {hostname}: {e}")

    # 2. Check for DMARC record
    dmarc_host = f"_dmarc.{hostname}"
    try:
        resolve_dns(dmarc_host, 'TXT')
    except Exception as e:
        findings.append({
            "severity": "LOW",
            "finding_type": "MISSING_DMARC",
            "title": "DMARC Kaydı Eksik",
            "evidence": f"{hostname} için _dmarc kaydı bulunamadı",
            "recommendation": "Alan adınızın kimlik avı (phishing) için kullanılmasını önlemek üzere bir DMARC politikası uygulayın."
        })

    # 3. Check for DNSSEC
    try:
        dns.resolver.resolve(hostname, 'DS')
    except Exception:
        # Many small sites don't have DNSSEC, so we'll mark it as INFO/LOW
        pass

    return findings
