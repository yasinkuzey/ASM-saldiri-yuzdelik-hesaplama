"""
ssrf_guard.py - SSRF protection for the Python worker.
Resolves a hostname and checks all returned IPs against blocked ranges.
"""
import ipaddress
import socket
from typing import List


# Private / reserved CIDR ranges to block
BLOCKED_NETWORKS = [
    ipaddress.ip_network("127.0.0.0/8"),       # Loopback
    ipaddress.ip_network("10.0.0.0/8"),         # Private class A
    ipaddress.ip_network("172.16.0.0/12"),      # Private class B
    ipaddress.ip_network("192.168.0.0/16"),     # Private class C
    ipaddress.ip_network("169.254.0.0/16"),     # Link-local
    ipaddress.ip_network("100.64.0.0/10"),      # CGNAT
    ipaddress.ip_network("0.0.0.0/8"),          # Reserved
    ipaddress.ip_network("240.0.0.0/4"),        # Reserved
    ipaddress.ip_network("::1/128"),            # IPv6 loopback
    ipaddress.ip_network("fc00::/7"),           # IPv6 unique local
    ipaddress.ip_network("fe80::/10"),          # IPv6 link-local
]


class SsrfError(Exception):
    pass


def resolve_and_validate(hostname: str) -> List[str]:
    """
    Resolves hostname to IPs, validates each against blocked ranges.
    Returns list of safe IP addresses.
    Raises SsrfError if any IP is private/reserved.
    """
    hostname = hostname.strip().lower()

    # Basic sanity check
    if not hostname or "/" in hostname or ":" in hostname or "@" in hostname:
        raise SsrfError(f"Invalid hostname format: {hostname}")

    if hostname in ("localhost", "localhost.localdomain"):
        raise SsrfError(f"Blocked hostname: {hostname}")

    try:
        infos = socket.getaddrinfo(hostname, None)
    except socket.gaierror as e:
        raise SsrfError(f"Cannot resolve hostname '{hostname}': {e}")

    if not infos:
        raise SsrfError(f"No DNS records for hostname: {hostname}")

    safe_ips = []
    for info in infos:
        ip_str = info[4][0]
        try:
            ip = ipaddress.ip_address(ip_str)
        except ValueError:
            continue

        for blocked in BLOCKED_NETWORKS:
            if ip in blocked:
                raise SsrfError(
                    f"SSRF blocked: hostname '{hostname}' resolves to "
                    f"{ip_str} which is in blocked range {blocked}"
                )

        safe_ips.append(ip_str)

    return list(set(safe_ips))


def validate_hostname_format(hostname: str) -> str:
    """
    Validates that hostname contains no URL components.
    Returns normalized hostname or raises ValueError.
    """
    hostname = hostname.strip()

    # Must not contain URL-like characters
    forbidden = ["http://", "https://", "://", "/", "@", " ", "#", "?", "="]
    for f in forbidden:
        if f in hostname:
            raise ValueError(f"Hostname must not contain '{f}': {hostname}")

    # Must not start or end with a dot
    if hostname.startswith(".") or hostname.endswith("."):
        raise ValueError(f"Invalid hostname: {hostname}")

    return hostname.lower()
