package com.homeassist.authservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResidentRegistrationRequest(
        @NotBlank String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 72) String password,
        @NotBlank String phone,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode
) {
}
