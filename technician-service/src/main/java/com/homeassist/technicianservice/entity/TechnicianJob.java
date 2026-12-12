package com.homeassist.technicianservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
        name = "technician_jobs",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_technician_jobs_maintenance_request_id",
                columnNames = "maintenance_request_id"
        ),
        indexes = @Index(name = "idx_technician_jobs_technician_id", columnList = "technician_id")
)
@Getter
@Setter
@NoArgsConstructor
public class TechnicianJob {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "maintenance_request_id", nullable = false, updatable = false)
    private Long maintenanceRequestId;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private Long technicianId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TechnicianJobStatus status;

    @Column(nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    void setInitialTimestamps() {
        Instant now = Instant.now();
        if (assignedAt == null) {
            assignedAt = now;
        }
        if (updatedAt == null) {
            updatedAt = assignedAt;
        }
    }

    @PreUpdate
    void updateTimestamp() {
        updatedAt = Instant.now();
    }
}
