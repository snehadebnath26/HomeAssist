package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.entity.Technician;
import com.homeassist.technicianservice.entity.TechnicianJob;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.exception.TechnicianJobNotFoundException;
import com.homeassist.technicianservice.exception.TechnicianNotFoundException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import com.homeassist.technicianservice.repository.TechnicianRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TechnicianJobLifecycleService {
    private static final List<TechnicianJobStatus> ACTIVE_STATUSES = List.of(
            TechnicianJobStatus.ASSIGNED,
            TechnicianJobStatus.ACCEPTED,
            TechnicianJobStatus.IN_PROGRESS
    );

    private final TechnicianRepository technicianRepository;
    private final TechnicianJobRepository technicianJobRepository;

    @Transactional
    public TechnicianJobResponse accept(Long technicianId, Long maintenanceRequestId) {
        return transition(technicianId, maintenanceRequestId, TechnicianJobStatus.ACCEPTED);
    }

    @Transactional
    public TechnicianJobResponse start(Long technicianId, Long maintenanceRequestId) {
        return transition(technicianId, maintenanceRequestId, TechnicianJobStatus.IN_PROGRESS);
    }

    @Transactional
    public TechnicianJobResponse complete(Long technicianId, Long maintenanceRequestId) {
        return transition(technicianId, maintenanceRequestId, TechnicianJobStatus.COMPLETED);
    }

    private TechnicianJobResponse transition(
            Long technicianId,
            Long maintenanceRequestId,
            TechnicianJobStatus targetStatus
    ) {
        Technician technician = technicianRepository.findByIdForUpdate(technicianId)
                .orElseThrow(() -> new TechnicianNotFoundException(technicianId));

        TechnicianJob job = technicianJobRepository.findByMaintenanceRequestIdForUpdate(maintenanceRequestId)
                .orElseThrow(() -> new TechnicianJobNotFoundException(technicianId, maintenanceRequestId));

        if (!technicianId.equals(job.getTechnicianId())) {
            throw new JobAssignmentConflictException(
                    "Maintenance request " + maintenanceRequestId
                            + " is assigned to another technician"
            );
        }

        if (job.getStatus() == targetStatus) {
            return toResponse(job);
        }

        if (!isAllowedTransition(job.getStatus(), targetStatus)) {
            throw new JobAssignmentConflictException(
                    "Cannot transition technician job from " + job.getStatus() + " to " + targetStatus
            );
        }

        job.setStatus(targetStatus);
        TechnicianJob savedJob = technicianJobRepository.saveAndFlush(job);

        if (targetStatus == TechnicianJobStatus.COMPLETED) {
            boolean anotherActiveJobExists = technicianJobRepository.existsByTechnicianIdAndStatusInAndIdNot(
                    technicianId,
                    ACTIVE_STATUSES,
                    job.getId()
            );
            technician.setAvailable(!anotherActiveJobExists);
            technicianRepository.save(technician);
        }

        return toResponse(savedJob);
    }

    private boolean isAllowedTransition(
            TechnicianJobStatus currentStatus,
            TechnicianJobStatus targetStatus
    ) {
        return switch (currentStatus) {
            case ASSIGNED -> targetStatus == TechnicianJobStatus.ACCEPTED;
            case ACCEPTED -> targetStatus == TechnicianJobStatus.IN_PROGRESS;
            case IN_PROGRESS -> targetStatus == TechnicianJobStatus.COMPLETED;
            case COMPLETED -> false;
        };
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
