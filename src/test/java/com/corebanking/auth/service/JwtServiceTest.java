package com.corebanking.auth.service;

import com.corebanking.auth.entity.Role;
import com.corebanking.auth.entity.User;
import com.corebanking.auth.security.JwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;
    private JwtDecoder jwtDecoder;
    private JwtEncoder jwtEncoder;

    @BeforeEach
    void setUp() {
        String secret = Base64.getEncoder().encodeToString(
                "01234567890123456789012345678901".getBytes()
        );

        JwtConfig jwtConfig = new JwtConfig();

        var secretKey = jwtConfig.jwtSecretKey(secret);
        jwtEncoder = jwtConfig.jwtEncoder(secretKey);
        jwtDecoder = jwtConfig.jwtDecoder(secretKey);

        jwtService = new JwtService(jwtEncoder, 900000);
    }

    @Test
    void shouldGenerateValidTokenWithExpectedClaims() {
        User user = new User(
                "testuser",
                "encoded-password",
                Role.CUSTOMER,
                null
        );

        String token = jwtService.generateToken(user);

        Jwt decodedToken = jwtDecoder.decode(token);

        assertThat(decodedToken.getSubject()).isEqualTo("testuser");
        assertThat(decodedToken.getClaimAsString("role"))
                .isEqualTo("CUSTOMER");
        assertThat(decodedToken.getClaimAsString("iss"))
                .isEqualTo("core-banking-system");
        assertThat(decodedToken.getExpiresAt()).isNotNull();
        assertThat(decodedToken.getIssuedAt()).isNotNull();
    }
    @Test
    void shouldRejectTokenWithInvalidIssuer() {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("another-service")
                .subject("testuser")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .claim("role", "CUSTOMER")
                .build();

        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        claims
                )
        ).getTokenValue();

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(RuntimeException.class);
    }

}
