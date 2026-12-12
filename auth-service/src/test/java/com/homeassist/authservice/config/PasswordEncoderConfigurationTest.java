package com.homeassist.authservice.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordEncoderConfigurationTest {
    @Test
    void configuredEncoderProducesBcryptCompatibleHashes() {
        PasswordEncoder passwordEncoder = new PasswordEncoderConfiguration().passwordEncoder();

        String passwordHash = passwordEncoder.encode("test-password");

        assertTrue(passwordHash.startsWith("$2a$") || passwordHash.startsWith("$2b$"));
        assertTrue(passwordEncoder.matches("test-password", passwordHash));
    }
}
