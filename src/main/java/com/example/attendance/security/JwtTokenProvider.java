package com.example.attendance.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.MalformedJwtException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Slf4j
@Service
public class JwtTokenProvider {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    // Token generation - main method used by your application
    public String generateToken(String email, String accountType, Long userId) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("accountType", accountType);
        claims.put("userId", userId);
        return createToken(claims, email);
    }

    // This method might not be used in your current setup
    public String generateToken(UserDetails userDetails) {
        return generateToken(new HashMap<>(), userDetails);
    }

    public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.putAll(extraClaims);
        // You might want to add accountType and userId here if needed
        return createToken(claims, userDetails.getUsername());
    }

    private String createToken(Map<String, Object> claims, String subject) {
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expiration * 1000))
                .signWith(getSignKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    // Token validation
    public Boolean validateToken(String token) {
        try {
            Jwts.parserBuilder()
                .setSigningKey(getSignKey())
                .build()
                .parseClaimsJws(token);
            return true;
        } catch (Exception e) {
            log.error("Token validation failed: {}", e.getMessage());
            return false;
        }
    }

    public Boolean validateToken(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return (username.equals(userDetails.getUsername()) && !isTokenExpired(token));
    }

    // Claims extraction - FIXED METHODS
    public String extractUsername(String token) {
        try {
            return extractClaim(token, Claims::getSubject);
        } catch (MalformedJwtException ex) {
            log.error("Invalid JWT token: {}", token);
            throw new BadCredentialsException("Invalid JWT token");
        }
    }

    public Long getUserIdFromToken(String token) {
        try {
            Claims claims = extractAllClaims(token);
            // Handle different claim structures
            if (claims.containsKey("userId")) {
                Object userIdObj = claims.get("userId");
                if (userIdObj instanceof Integer) {
                    return ((Integer) userIdObj).longValue();
                } else if (userIdObj instanceof Long) {
                    return (Long) userIdObj;
                } else if (userIdObj instanceof String) {
                    return Long.parseLong((String) userIdObj);
                }
            }
            log.warn("userId claim not found or invalid in token");
            return null;
        } catch (Exception e) {
            log.error("Error extracting userId from token: {}", e.getMessage());
            return null;
        }
    }

    public String getAccountTypeFromToken(String token) {
        try {
            Claims claims = extractAllClaims(token);
            // Handle different claim structures
            if (claims.containsKey("accountType")) {
                Object accountTypeObj = claims.get("accountType");
                if (accountTypeObj instanceof String) {
                    return (String) accountTypeObj;
                }
            }
            log.warn("accountType claim not found or invalid in token");
            return null;
        } catch (Exception e) {
            log.error("Error extracting accountType from token: {}", e.getMessage());
            return null;
        }
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(getSignKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (MalformedJwtException ex) {
            log.error("Invalid JWT token format");
            throw ex;
        } catch (Exception ex) {
            log.error("JWT processing error", ex);
            throw new BadCredentialsException("Invalid JWT token");
        }
    }

    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Key getSignKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    // Add this method to help with debugging
    public void debugToken(String token) {
        try {
            Claims claims = extractAllClaims(token);
            log.debug("Token claims: {}", claims);
            log.debug("Subject: {}", claims.getSubject());
            log.debug("Account Type: {}", claims.get("accountType"));
            log.debug("User ID: {}", claims.get("userId"));
        } catch (Exception e) {
            log.error("Debug token failed: {}", e.getMessage());
        }
    }
}