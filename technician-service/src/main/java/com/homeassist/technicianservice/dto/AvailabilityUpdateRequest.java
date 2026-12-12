package com.homeassist.technicianservice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AvailabilityUpdateRequest {
    @NotNull
    private Boolean available;
}
