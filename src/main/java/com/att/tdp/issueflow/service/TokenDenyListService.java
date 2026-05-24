package com.att.tdp.issueflow.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

// Server-side JWT deny-list for logout.
// Entries are lost on restart — acceptable for this assignment; production would use Redis with TTL.
@Service
public class TokenDenyListService {

    // ConcurrentHashMap is thread-safe for concurrent HTTP requests
    private final ConcurrentHashMap<String, Instant> deniedTokens = new ConcurrentHashMap<>();

    public void deny(String jti, Instant expiry) {
        deniedTokens.put(jti, expiry);
        // Lazy purge on every logout call to bound memory growth without a background thread
        purgeExpired();
    }

    public boolean isDenied(String jti) {
        Instant expiry = deniedTokens.get(jti);
        if (expiry == null) return false;
        // Token has expired naturally — it cannot be used anyway; evict to free memory
        if (Instant.now().isAfter(expiry)) {
            deniedTokens.remove(jti);
            return false;
        }
        return true;
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        deniedTokens.entrySet().removeIf(e -> now.isAfter(e.getValue()));
    }
}
