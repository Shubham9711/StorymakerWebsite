package com.storymaker.security;

import com.storymaker.entity.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * JWT Service — handles all token creation, parsing, and validation.
 *
 * Why JJWT (io.jsonwebtoken) instead of nimbus-jose-jwt?
 * JJWT has a cleaner, more Java-idiomatic API and is the most widely used
 * JWT library in the Spring ecosystem. Nimbus is more feature-complete for
 * OAuth2/OIDC flows but overkill for our custom JWT pattern.
 *
 * Token structure:
 *   Header: { alg: HS256, typ: JWT }
 *   Payload: {
 *     sub: "user@email.com",   // Subject = email (unique user identifier)
 *     role: "ROLE_USER",       // Embedded role — no DB lookup needed per request
 *     userId: "uuid-string",   // User UUID for service-layer lookups
 *     iat: <issued-at>,
 *     exp: <expiry>
 *   }
 *   Signature: HMAC-SHA256 of header.payload using JWT_SECRET
 *
 * Security note: The secret must be at least 64 characters (512 bits) for HS256.
 * Use: openssl rand -base64 64
 */
@Service
@Slf4j
public class JwtService {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration-ms}")
    private long jwtExpirationMs;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    // =========================================================================
    // Token Generation
    // =========================================================================

    /**
     * Generates an access token for an authenticated user.
     * Embeds role and userId as custom claims to avoid extra DB lookups on every request.
     */
    public String generateAccessToken(UserDetails userDetails) {
        // Cast is safe — UserDetails IS always a User entity in our app
        User user = (User) userDetails;

        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("role", user.getRole().name());
        extraClaims.put("userId", user.getId().toString());

        // Subject = email (the unique auth identifier), not the display username
        return buildToken(extraClaims, user.getEmail(), jwtExpirationMs);
    }

    /**
     * Generates a refresh token. Contains only the subject (email) — no role/userId.
     * If a refresh token is ever compromised, the attacker cannot read sensitive claims.
     */
    public String generateRefreshToken(UserDetails userDetails) {
        User user = (User) userDetails;
        return buildToken(new HashMap<>(), user.getEmail(), refreshExpirationMs);
    }

    private String buildToken(Map<String, Object> claims, String subject, long expirationMs) {
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(getSigningKey(), Jwts.SIG.HS256)
                .compact();
    }

    // =========================================================================
    // Token Validation
    // =========================================================================

    /**
     * Validates the token:
     * 1. Signature must match our secret (prevents tampering)
     * 2. Token must not be expired
     * 3. Subject (email) must match the provided UserDetails
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        try {
            final String email = extractEmail(token);
            // Compare with the user's email — that is what the JWT subject stores
            final String userEmail = ((User) userDetails).getEmail();
            return email.equals(userEmail) && !isTokenExpired(token);
        } catch (JwtException e) {
            log.warn("JWT validation failed: {}", e.getMessage());
            return false;
        }
    }

    public boolean isTokenExpired(String token) {
        try {
            return extractExpiration(token).before(new Date());
        } catch (ExpiredJwtException e) {
            return true;
        }
    }

    // =========================================================================
    // Claims Extraction
    // =========================================================================

    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String extractRole(String token) {
        return extractClaim(token, claims -> claims.get("role", String.class));
    }

    public String extractUserId(String token) {
        return extractClaim(token, claims -> claims.get("userId", String.class));
    }

    public long getAccessTokenExpirationMs() {
        return jwtExpirationMs;
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        // parserBuilder() will throw a JwtException subclass for any issue:
        // ExpiredJwtException, MalformedJwtException, SignatureException, etc.
        // These are all caught by the JWT authentication filter or GlobalExceptionHandler.
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Derives the HMAC-SHA256 signing key from the base64-encoded JWT_SECRET.
     * Using Keys.hmacShaKeyFor() ensures the key meets the minimum length requirement
     * for HS256 and throws a clear error if it doesn't, rather than silently using a weak key.
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
