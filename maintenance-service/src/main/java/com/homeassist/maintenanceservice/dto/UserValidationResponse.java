package com.homeassist.maintenanceservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UserValidationResponse(Long id) {
}
