package com.service.session.jwt;

import com.service.session.props.SessionJwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * HS256 access JWT issue/parse; secret padded to 256 bit when short.
 */
@RequiredArgsConstructor
public class JwtTokenProvider {

    private final SessionJwtProperties jwtProperties;

    public String createAccessToken(Long userId, String username) {
        Date now = new Date();
        long expMs = jwtProperties.getAccessExpireMinutes() * 60L * 1000L;
        Date exp = new Date(now.getTime() + expMs);
        SecretKey key = Keys.hmacShaKeyFor(padSecret(jwtProperties.getSecret()).getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .claim("username", username)
                .setIssuedAt(now)
                .setExpiration(exp)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims parse(String token) {
        SecretKey key = Keys.hmacShaKeyFor(padSecret(jwtProperties.getSecret()).getBytes(StandardCharsets.UTF_8));
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private static String padSecret(String s) {
        if (s.length() >= 32) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < 32) {
            sb.append(s);
        }
        return sb.substring(0, 32);
    }
}
