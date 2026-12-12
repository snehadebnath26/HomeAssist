package com.homeassist.authservice.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TechnicianProfileResponse(Long id, String email) {
}
