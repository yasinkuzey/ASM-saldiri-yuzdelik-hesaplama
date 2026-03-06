package com.asm.security;

import org.springframework.stereotype.Component;
import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * SSRF Guard: validates that a hostname resolves to a public (non-private) IP address.
 * Blocks RFC 1918, loopback, link-local, and IPv6 private ranges.
 */
@Component
public class SsrfGuard {

    private static final String[] BLOCKED_PATTERNS = {
        "localhost"
    };

    /**
     * Validates that the hostname is safe to scan.
     * Throws IllegalArgumentException if SSRF risk detected.
     */
    public void validate(String hostname) {
        if (hostname == null || hostname.isBlank()) {
            throw new IllegalArgumentException("Hostname cannot be blank");
        }

        // Block obvious local names
        String lower = hostname.toLowerCase();
        for (String blocked : BLOCKED_PATTERNS) {
            if (lower.equals(blocked) || lower.endsWith("." + blocked)) {
                throw new IllegalArgumentException("Hostname resolves to a private/local address: " + hostname);
            }
        }

        // Resolve all IP addresses
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(hostname);
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Cannot resolve hostname: " + hostname);
        }

        for (InetAddress addr : addresses) {
            checkIpSafety(addr, hostname);
        }
    }

    private void checkIpSafety(InetAddress addr, String hostname) {
        if (addr.isLoopbackAddress()) {
            throw new IllegalArgumentException("Hostname " + hostname + " resolves to loopback address");
        }
        if (addr.isSiteLocalAddress()) {
            throw new IllegalArgumentException("Hostname " + hostname + " resolves to private/site-local address");
        }
        if (addr.isLinkLocalAddress()) {
            throw new IllegalArgumentException("Hostname " + hostname + " resolves to link-local address");
        }
        if (addr.isAnyLocalAddress()) {
            throw new IllegalArgumentException("Hostname " + hostname + " resolves to wildcard address");
        }
        if (addr.isMulticastAddress()) {
            throw new IllegalArgumentException("Hostname " + hostname + " resolves to multicast address");
        }

        // Additional CIDR checks
        byte[] raw = addr.getAddress();
        if (raw.length == 4) {
            checkIpv4(raw, hostname);
        } else if (raw.length == 16) {
            checkIpv6(raw, hostname);
        }
    }

    private void checkIpv4(byte[] raw, String hostname) {
        int a = raw[0] & 0xFF;
        int b = raw[1] & 0xFF;

        // 127.0.0.0/8 (loopback - covered above but double-check)
        if (a == 127) block(hostname, "127.0.0.0/8");
        // 10.0.0.0/8
        if (a == 10) block(hostname, "10.0.0.0/8");
        // 172.16.0.0/12
        if (a == 172 && b >= 16 && b <= 31) block(hostname, "172.16.0.0/12");
        // 192.168.0.0/16
        if (a == 192 && b == 168) block(hostname, "192.168.0.0/16");
        // 169.254.0.0/16 (link-local)
        if (a == 169 && b == 254) block(hostname, "169.254.0.0/16");
        // 100.64.0.0/10 (CGNAT)
        if (a == 100 && b >= 64 && b <= 127) block(hostname, "100.64.0.0/10");
        // 0.0.0.0/8
        if (a == 0) block(hostname, "0.0.0.0/8");
        // 240.0.0.0/4 (reserved)
        if (a >= 240) block(hostname, "240.0.0.0/4");
    }

    private void checkIpv6(byte[] raw, String hostname) {
        // ::1 loopback
        boolean isLoopback = true;
        for (int i = 0; i < 15; i++) {
            if (raw[i] != 0) { isLoopback = false; break; }
        }
        if (isLoopback && raw[15] == 1) block(hostname, "::1");

        // fc00::/7 (unique local)
        if ((raw[0] & 0xFE) == 0xFC) block(hostname, "fc00::/7");
        // fe80::/10 (link-local)
        if (raw[0] == (byte)0xFE && (raw[1] & 0xC0) == 0x80) block(hostname, "fe80::/10");
    }

    private void block(String hostname, String cidr) {
        throw new IllegalArgumentException(
            "Hostname " + hostname + " resolves to a blocked IP range (" + cidr + ") - SSRF protection"
        );
    }
}
