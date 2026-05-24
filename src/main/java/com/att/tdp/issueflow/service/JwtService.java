package com.att.tdp.issueflow.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationSeconds;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration}") long expirationSeconds) {
        // Decode the Base64 config value into a SecretKey so jjwt can sign and verify.
        // The key must be at least 256 bits for HMAC-SHA256.
        this.signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        this.expirationSeconds = expirationSeconds;
    }

    public String generateToken(String username, Long userId) {
        long nowMs = System.currentTimeMillis();
        return Jwts.builder()
                // jti (JWT ID) is a unique identifier per token — the deny-list uses it on logout.
                // Without jti we could only blacklist by subject, revoking all sessions for that user.
                .id(UUID.randomUUID().toString())
                .subject(username)
                .claim("userId", userId)
                .issuedAt(new Date(nowMs))
                .expiration(new Date(nowMs + expirationSeconds * 1000))
                .signWith(signingKey)
                .compact();
    }

    // Throws JwtException (expired, malformed, bad signature) — callers must catch.
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }
}
