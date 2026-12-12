package com.homeassist.maintenanceservice.dto;

import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.entity.MaintenancePriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateMaintenanceRequest {
    @NotNull
    @Positive
    private Long userId;

    @NotBlank
    @Size(max = 150)
    private String title;

    @NotBlank
    private String description;

    @NotNull
    private MaintenanceCategory category;

    @NotNull
    private MaintenancePriority priority;
}
