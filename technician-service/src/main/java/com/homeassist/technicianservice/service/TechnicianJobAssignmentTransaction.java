package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.entity.Technician;
import com.homeassist.technicianservice.entity.TechnicianJob;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.exception.TechnicianNotFoundException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import com.homeassist.technicianservice.repository.TechnicianRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class TechnicianJobAssignmentTransaction {
    private final TechnicianRepository technicianRepository;
    private final TechnicianJobRepository technicianJobRepository;

    @Transactional
    public TechnicianJobResponse assign(Long technicianId, Long maintenanceRequestId) {
        Technician technician = technicianRepository.findByIdForUpdate(technicianId)
                .orElseThrow(() -> new TechnicianNotFoundException(technicianId));

        TechnicianJob existingJob = technicianJobRepository.findByMaintenanceRequestId(maintenanceRequestId)
                .orElse(null);
        if (existingJob != null) {
            if (existingJob.getTechnicianId().equals(technicianId)) {
                return toResponse(existingJob);
            }
            throw alreadyAssigned(maintenanceRequestId);
        }

        if (!technician.isAvailable()) {
            throw new JobAssignmentConflictException(
                    "Technician " + technicianId + " is unavailable"
            );
        }

        Instant now = Instant.now();
        TechnicianJob job = new TechnicianJob();
        job.setMaintenanceRequestId(maintenanceRequestId);
        job.setTechnicianId(technicianId);
        job.setStatus(TechnicianJobStatus.ASSIGNED);
        job.setAssignedAt(now);
        job.setUpdatedAt(now);

        TechnicianJob savedJob = technicianJobRepository.saveAndFlush(job);
        technician.setAvailable(false);
        technicianRepository.save(technician);

        return toResponse(savedJob);
    }

    private JobAssignmentConflictException alreadyAssigned(Long maintenanceRequestId) {
        return new JobAssignmentConflictException(
                "Maintenance request " + maintenanceRequestId + " is already assigned to another technician"
        );
    }

    private TechnicianJobResponse toResponse(TechnicianJob job) {
        return new TechnicianJobResponse(
                job.getId(),
                job.getMaintenanceRequestId(),
                job.getTechnicianId(),
                job.getStatus(),
                job.getAssignedAt(),
                job.getUpdatedAt()
        );
    }
}
