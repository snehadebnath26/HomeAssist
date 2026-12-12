package com.homeassist.authservice.security;

import com.homeassist.authservice.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TechnicianActivationAuthorizerTest {
    private static final String VALID_KEY = "local-provisioning-key-with-at-least-32-bytes";

    @Test
    void acceptsMatchingConfiguredProvisioningKey() {
        new TechnicianActivationAuthorizer(VALID_KEY).authorize(VALID_KEY);
    }

    @Test
    void rejectsMissingOrIncorrectProvisioningKey() {
        TechnicianActivationAuthorizer authorizer = new TechnicianActivationAuthorizer(VALID_KEY);

        ApiException missingKey = assertThrows(ApiException.class, () -> authorizer.authorize(null));
        ApiException incorrectKey = assertThrows(ApiException.class, () -> authorizer.authorize("wrong-key"));

        assertEquals(HttpStatus.UNAUTHORIZED, missingKey.getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED, incorrectKey.getStatus());
    }

    @Test
    void failsClosedWhenProvisioningKeyIsNotConfiguredOrTooShort() {
        ApiException missingKey = assertThrows(
                ApiException.class,
                () -> new TechnicianActivationAuthorizer("").authorize(VALID_KEY)
        );
        ApiException shortKey = assertThrows(
                ApiException.class,
                () -> new TechnicianActivationAuthorizer("short").authorize("short")
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, missingKey.getStatus());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, shortKey.getStatus());
    }
}
