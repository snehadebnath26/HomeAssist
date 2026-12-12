package com.homeassist.authservice.dto;

public record AuthTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        AuthAccountResponse account
) {
}
