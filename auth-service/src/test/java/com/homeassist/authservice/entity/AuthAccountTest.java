package com.homeassist.authservice.entity;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthAccountTest {
    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void emailIsTrimmedAndNormalizedToLowercase() {
        AuthAccount account = validResidentAccount();
        account.setEmail("  Resident@Example.COM  ");

        assertEquals("resident@example.com", account.getEmail());
    }

    @Test
    void residentRequiresLinkedProfileId() {
        AuthAccount account = validResidentAccount();
        account.setPrincipalId(null);

        assertFalse(validator.validate(account).isEmpty());
    }

    @Test
    void adminMayHaveNullProfileId() {
        AuthAccount account = validResidentAccount();
        account.setRole(Role.ADMIN);
        account.setPrincipalType(PrincipalType.ADMIN);
        account.setPrincipalId(null);
        account.setEmail("admin@example.com");

        assertTrue(validator.validate(account).isEmpty());
    }

    private AuthAccount validResidentAccount() {
        AuthAccount account = new AuthAccount();
        account.setEmail("resident@example.com");
        account.setPasswordHash("$2a$10$exampleBcryptCompatibleHashValue");
        account.setRole(Role.RESIDENT);
        account.setPrincipalType(PrincipalType.RESIDENT);
        account.setPrincipalId(12L);
        account.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        account.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return account;
    }
}
