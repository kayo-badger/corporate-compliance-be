package com.fw.finora.security;

import com.fw.finora.exception.UnauthorizedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.*;
import java.util.function.Function;

@Service
public class JwtService {
    private final SecretKey secretKey;


    public JwtService(@Value("${app.jwt.secret}") String base64Secret) {
        this.secretKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(base64Secret));
    }

    public String generateAccessToken(List<String> permission, String userName, Date issuedAt, Date expiration) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("roles", permission);
        return buildToken(claims, userName, issuedAt, expiration);
    }

    public String generateRefreshToken(String userName, Date issuedAt, Date expiry) {
        return buildRefreshToken(userName, issuedAt, expiry);
    }

    private String buildRefreshToken(String userName, Date now, Date expiry) {
        return Jwts.builder().subject(userName).claim("typ", "refresh").issuedAt(now).expiration(expiry).signWith(secretKey).compact();
    }

    private String buildToken(Map<String, Object> extraClaims, String subject, Date now, Date expiry) {

        return Jwts.builder().claims(extraClaims).subject(subject).claim("typ", "access").issuedAt(now).expiration(expiry).signWith(secretKey).compact();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        String username = extractUsername(token);
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        return extractClaim(token, Claims::getExpiration).before(new Date());
    }

    public String extractValidUserName(String token) {
        Claims claims = extractAllClaims(token);
        if (!"access".equals(claims.get("typ", String.class))) {
            throw new UnauthorizedException("Invalid token");
        }
        return extractClaim(token, Claims::getSubject);
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token).getPayload();
    }

}
