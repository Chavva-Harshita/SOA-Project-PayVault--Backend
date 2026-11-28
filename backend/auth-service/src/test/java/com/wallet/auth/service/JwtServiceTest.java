
package com.wallet.auth.service;

import com.wallet.auth.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    private static final String SECRET =
            "payvault-test-secret-key-for-jwt-testing-123456";

    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();

        ReflectionTestUtils.setField(jwtService, "secretKey", SECRET);
        ReflectionTestUtils.setField(jwtService, "expirationTime", 3600000L);

        signingKey = Keys.hmacShaKeyFor(
                SECRET.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Test
    void generateTokenSuccessfully() {
        User user = new User(
                "testuser", "test@gmail.com", "password", "USER"
        );

        ReflectionTestUtils.setField(user, "id", 101L);

        String token = jwtService.generateToken(user);

        assertThat(token).isNotBlank();
        assertThat(jwtService.isTokenValid(token)).isTrue();
    }

    @Test
    void extractUsernameSuccessfully() {
        User user = new User(
                "testuser", "test@gmail.com", "password", "USER"
        );

        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractUsername(token))
                .isEqualTo("testuser");
    }

    @Test
    void extractUserIdSuccessfully() {
        User user = new User(
                "testuser", "test@gmail.com", "password", "USER"
        );

        ReflectionTestUtils.setField(user, "id", 101L);

        String token = jwtService.generateToken(user);

        Long userId = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get("userId", Long.class);

        assertThat(userId).isEqualTo(101L);
    }

    @Test
    void extractUserRoleSuccessfully() {
        User user = new User(
                "admin", "admin@gmail.com", "password", "ADMIN"
        );

        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractRole(token))
                .isEqualTo("ADMIN");
    }

    @Test
    void validateCorrectTokenSuccessfully() {
        User user = new User(
                "testuser", "test@gmail.com", "password", "USER"
        );

        String token = jwtService.generateToken(user);

        assertThat(jwtService.isTokenValid(token)).isTrue();
    }

    @Test
    void rejectInvalidToken() {
        assertThat(jwtService.isTokenValid("invalid-token")).isFalse();
    }

    @Test
    void rejectExpiredToken() {
        Date expiredDate = new Date(System.currentTimeMillis() - 10000);

        String token = Jwts.builder()
                .subject("testuser")
                .issuedAt(new Date(System.currentTimeMillis() - 20000))
                .expiration(expiredDate)
                .signWith(signingKey)
                .compact();

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }
}
