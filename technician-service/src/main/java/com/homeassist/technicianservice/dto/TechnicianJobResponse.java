package com.homeassist.technicianservice.dto;

import com.homeassist.technicianservice.entity.TechnicianJobStatus;

import java.time.Instant;

public record TechnicianJobResponse(
        Long id,
        Long maintenanceRequestId,
        Long technicianId,
        TechnicianJobStatus status,
        Instant assignedAt,
        Instant updatedAt
) {
}
