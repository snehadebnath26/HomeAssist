package com.homeassist.authservice.security;

import com.homeassist.authservice.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class TechnicianActivationAuthorizer {
    private final String configuredKey;

    public TechnicianActivationAuthorizer(
            @Value("${homeassist.security.technician-activation-key:}") String configuredKey
    ) {
        this.configuredKey = configuredKey;
    }

    public void authorize(String providedKey) {
        if (!StringUtils.hasText(configuredKey)
                || configuredKey.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Technician activation provisioning is not configured."
            );
        }
        byte[] expected = configuredKey.getBytes(StandardCharsets.UTF_8);
        byte[] provided = providedKey == null
                ? new byte[0]
                : providedKey.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, provided)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Provisioning authorization failed.");
        }
    }
}
