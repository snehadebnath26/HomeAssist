package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.entity.TechnicianJob;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.exception.TechnicianJobNotFoundException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TechnicianJobAssignmentService {
    private final TechnicianJobAssignmentTransaction assignmentTransaction;
    private final TechnicianJobRepository technicianJobRepository;

    public TechnicianJobResponse assign(Long technicianId, Long maintenanceRequestId) {
        try {
            return assignmentTransaction.assign(technicianId, maintenanceRequestId);
        } catch (DataIntegrityViolationException exception) {
            return resolveConcurrentAssignment(technicianId, maintenanceRequestId, exception);
        }
    }

    @Transactional(readOnly = true)
    public TechnicianJobResponse getJob(Long technicianId, Long maintenanceRequestId) {
        return technicianJobRepository.findByTechnicianIdAndMaintenanceRequestId(
                        technicianId,
                        maintenanceRequestId
                )
                .map(TechnicianJobAssignmentService::toResponse)
                .orElseThrow(() -> new TechnicianJobNotFoundException(technicianId, maintenanceRequestId));
    }

    @Transactional(readOnly = true)
    public TechnicianJobResponse getJobForTechnician(Long technicianId, Long maintenanceRequestId) {
        technicianJobRepository.findByMaintenanceRequestId(maintenanceRequestId)
                .filter(job -> !technicianId.equals(job.getTechnicianId()))
                .ifPresent(job -> {
                    throw new AccessDeniedException("This job is assigned to another technician.");
                });
        return getJob(technicianId, maintenanceRequestId);
    }

    private TechnicianJobResponse resolveConcurrentAssignment(
            Long technicianId,
            Long maintenanceRequestId,
            DataIntegrityViolationException originalException
    ) {
        return technicianJobRepository.findByMaintenanceRequestId(maintenanceRequestId)
                .map(existingJob -> {
                    if (existingJob.getTechnicianId().equals(technicianId)) {
                        return toResponse(existingJob);
                    }
                    throw new JobAssignmentConflictException(
                            "Maintenance request " + maintenanceRequestId
                                    + " is already assigned to another technician"
                    );
                })
                .orElseThrow(() -> originalException);
    }

    private static TechnicianJobResponse toResponse(TechnicianJob job) {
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
