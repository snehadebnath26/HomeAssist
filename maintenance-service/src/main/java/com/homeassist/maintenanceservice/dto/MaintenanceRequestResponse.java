package com.homeassist.maintenanceservice.dto;

import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.entity.MaintenancePriority;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;

import java.time.Instant;

public record MaintenanceRequestResponse(
        Long id,
        Long userId,
        Long technicianId,
        String title,
        String description,
        MaintenanceCategory category,
        MaintenancePriority priority,
        MaintenanceStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
