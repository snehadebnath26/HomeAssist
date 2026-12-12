package com.homeassist.maintenanceservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Set;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AvailableTechnicianResponse(
        Long id,
        Set<String> skills,
        boolean available
) {
}
