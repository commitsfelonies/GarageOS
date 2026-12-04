package com.garageos.identity.internal;

import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.security.AuthenticatedPrincipal;
import com.garageos.shared.security.TokenAuthenticator;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
class JwtService implements TokenAuthenticator {

    private final SecretKey signingKey;
    private final long accessTokenTtlMinutes;

    JwtService(GarageOsProperties properties) {
        String configuredSecret = properties.getSecurity().getJwtSecret();
        if (configuredSecret == null || configuredSecret.length() < 32) {
            throw new IllegalStateException("garageos.security.jwt-secret must be at least 32 characters");
        }
        byte[] keyBytes = sha256(configuredSecret);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessTokenTtlMinutes = properties.getSecurity().getAccessTokenTtlMinutes();
    }

    String generateAccessToken(UserEntity user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(accessTokenTtlMinutes, ChronoUnit.MINUTES);

        return Jwts.builder()
            .subject(user.getId().toString())
            .claim("email", user.getEmail())
            .claim("fullName", user.getFullName())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(signingKey)
            .compact();
    }

    @Override
    public Optional<AuthenticatedPrincipal> authenticateBearerToken(String token) {
        try {
            Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

            UUID userId = UUID.fromString(claims.getSubject());
            String email = claims.get("email", String.class);
            String fullName = claims.get("fullName", String.class);
            if (email == null || fullName == null) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedPrincipal(userId, email, fullName));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private static byte[] sha256(String input) {
        try {
            return MessageDigest.getInstance("SHA-256")
                .digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
