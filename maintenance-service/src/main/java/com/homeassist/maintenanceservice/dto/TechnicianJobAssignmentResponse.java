package com.homeassist.maintenanceservice.dto;

import java.time.Instant;

public record TechnicianJobAssignmentResponse(
        Long id,
        Long maintenanceRequestId,
        Long technicianId,
        String status,
        Instant assignedAt,
        Instant updatedAt
) {
}
