"""
subdomain_scanner.py - Passive subdomain discovery via crt.sh.
"""
import requests
import re
from typing import List, Dict, Any

def scan_subdomains(domain: str) -> List[Dict[str, Any]]:
    findings = []
    subdomains = set()
    
    try:
        # Use crt.sh for passive discovery (Certificate Transparency logs)
        url = f"https://crt.sh/?q=%.{domain}&output=json"
        response = requests.get(url, timeout=20)
        
        if response.status_code == 200:
            data = response.json()
            for entry in data:
                name = entry['name_value']
                # Clean up results (remove wildcards and split multiple names)
                names = name.split('\n')
                for n in names:
                    n = n.strip().lower()
                    if n.endswith(domain) and '*' not in n and n != domain:
                        subdomains.add(n)
            
            if subdomains:
                findings.append({
                    "severity": "INFO",
                    "finding_type": "SUBDOMAINS_DISCOVERED",
                    "title": f"{len(subdomains)} adet alt alan adı (subdomain) keşfedildi",
                    "evidence": ", ".join(list(subdomains)[:10]) + ("..." if len(subdomains) > 10 else ""),
                    "recommendation": "Keşfedilen alt alan adlarını; yaygınlaştırma, geliştirme veya kullanımdan kaldırılması gereken unutulmuş varlıklar açısından inceleyin."
                })
                
    except Exception as e:
        # Passive scan failures shouldn't break the main flow
        pass
        
    return findings
