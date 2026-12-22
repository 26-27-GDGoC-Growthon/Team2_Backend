package com.growthon.gonggwasa.global.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtProvider {
    public enum TokenType { ACCESS, REFRESH }

    private static final String TYPE_CLAIM = "typ";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtProvider(@Value("${app.jwt.secret}") String secret,
                       @Value("${app.jwt.access-exp}") long accessExp,
                       @Value("${app.jwt.refresh-exp}") long refreshExp) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = Duration.ofMillis(accessExp);
        this.refreshTtl = Duration.ofMillis(refreshExp);
    }

    public String issue(long userId, TokenType type) {
        Instant now = Instant.now();
        Duration ttl = type == TokenType.ACCESS ? accessTtl : refreshTtl;
        return Jwts.builder()
                .subject(Long.toString(userId))
                .claim(TYPE_CLAIM, type.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    /** 토큰이 유효하고 기대한 종류면 사용자 id를, 아니면 null을 돌려준다. */
    public Long verify(String token, TokenType expected) {
        try {
            Claims claims = Jwts.parser().verifyWith(key)
                    .build().parseSignedClaims(token).getPayload();
            if (!expected.name().equals(claims.get(TYPE_CLAIM, String.class))) {
                return null;
            }
            return Long.valueOf(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    public long accessTtlSeconds() {
        return accessTtl.toSeconds();
    }
}
