package io.github.ripliquid.cloudops.config;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    private static final String ISSUER = "https://cognito.example.test/pool";
    private static final String CLIENT_ID = "cloudops-test-client";

    private final Instant now = Instant.now();

    @Test
    void acceptsValidCognitoAccessTokenClaims() {
        assertFalse(hasValidationErrors(ISSUER, CLIENT_ID, "access", now.plusSeconds(300)));
    }

    @Test
    void rejectsUnexpectedIssuerClientOrTokenUse() {
        assertTrue(hasValidationErrors("https://other.example.test/pool", CLIENT_ID, "access", now.plusSeconds(300)));
        assertTrue(hasValidationErrors(ISSUER, "other-client", "access", now.plusSeconds(300)));
        assertTrue(hasValidationErrors(ISSUER, CLIENT_ID, "id", now.plusSeconds(300)));
    }

    @Test
    void rejectsExpiredAccessToken() {
        assertTrue(hasValidationErrors(ISSUER, CLIENT_ID, "access", now.minusSeconds(300)));
    }

    @Test
    void rejectsAccessTokenWithoutExpiry() {
        assertTrue(hasValidationErrors(ISSUER, CLIENT_ID, "access", null));
    }

    private boolean hasValidationErrors(String issuer, String clientId, String tokenUse, Instant expiresAt) {
        Jwt.Builder token = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .issuer(issuer)
                .issuedAt(now.minusSeconds(600))
                .claim("client_id", clientId)
                .claim("token_use", tokenUse);
        if (expiresAt != null) {
            token.expiresAt(expiresAt);
        }
        return SecurityConfig.cognitoAccessTokenValidator(ISSUER, CLIENT_ID).validate(token.build()).hasErrors();
    }
}
