package com.homeassist.authservice.client.dto;

public record UserProfileCreateRequest(
        String name,
        String email,
        String password,
        String phone,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode
) {
}
