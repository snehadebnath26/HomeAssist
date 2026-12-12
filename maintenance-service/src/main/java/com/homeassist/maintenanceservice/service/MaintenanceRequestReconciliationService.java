package com.homeassist.maintenanceservice.service;

import com.homeassist.maintenanceservice.dto.MaintenanceRequestResponse;
import com.homeassist.maintenanceservice.dto.TechnicianJobAssignmentResponse;
import com.homeassist.maintenanceservice.entity.MaintenanceRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import com.homeassist.maintenanceservice.exception.MaintenanceRequestNotFoundException;
import com.homeassist.maintenanceservice.exception.MaintenanceStatusConflictException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceCommunicationException;
import com.homeassist.maintenanceservice.repository.MaintenanceRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class MaintenanceRequestReconciliationService {
    private final MaintenanceRequestRepository maintenanceRequestRepository;
    private final Clock clock;

    @Transactional
    public MaintenanceRequestResponse applyVerifiedAssignment(
            Long id,
            Long technicianId,
            TechnicianJobAssignmentResponse verifiedJob
    ) {
        if (verifiedJob == null
                || !id.equals(verifiedJob.maintenanceRequestId())
                || !technicianId.equals(verifiedJob.technicianId())
                || !"ASSIGNED".equals(verifiedJob.status())) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service did not confirm the requested assignment."
            );
        }

        MaintenanceRequest request = maintenanceRequestRepository.findById(id)
                .orElseThrow(() -> new MaintenanceRequestNotFoundException(id));
        if (request.getStatus() == MaintenanceStatus.ASSIGNED
                && technicianId.equals(request.getTechnicianId())) {
            return toResponse(request);
        }
        if (request.getStatus() != MaintenanceStatus.PENDING
                && request.getStatus() != MaintenanceStatus.ASSIGNED) {
            throw new MaintenanceStatusConflictException(
                    "Only a pending or already-assigned request can be reconciled as assigned"
            );
        }
        if (request.getTechnicianId() != null && !request.getTechnicianId().equals(technicianId)) {
            throw new MaintenanceStatusConflictException(
                    "The supplied technician does not match the maintenance request assignment"
            );
        }

        request.setTechnicianId(technicianId);
        request.setStatus(MaintenanceStatus.ASSIGNED);
        request.setUpdatedAt(clock.instant());
        return toResponse(request);
    }

    @Transactional
    public MaintenanceRequestResponse applyVerifiedCompletion(
            Long id,
            Long technicianId,
            TechnicianJobAssignmentResponse verifiedJob
    ) {
        if (verifiedJob == null
                || !id.equals(verifiedJob.maintenanceRequestId())
                || !technicianId.equals(verifiedJob.technicianId())
                || !"COMPLETED".equals(verifiedJob.status())) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service did not confirm the requested completion."
            );
        }

        MaintenanceRequest request = maintenanceRequestRepository.findById(id)
                .orElseThrow(() -> new MaintenanceRequestNotFoundException(id));
        if (request.getTechnicianId() == null || !request.getTechnicianId().equals(technicianId)) {
            throw new MaintenanceStatusConflictException(
                    "The supplied technician does not match the maintenance request assignment"
            );
        }
        if (request.getStatus() == MaintenanceStatus.CANCELLED) {
            throw new MaintenanceStatusConflictException(
                    "A cancelled maintenance request cannot be reconciled as completed"
            );
        }
        if (request.getStatus() != MaintenanceStatus.COMPLETED) {
            request.setStatus(MaintenanceStatus.COMPLETED);
            request.setUpdatedAt(clock.instant());
        }

        return toResponse(request);
    }

    private MaintenanceRequestResponse toResponse(MaintenanceRequest request) {
        return new MaintenanceRequestResponse(
                request.getId(),
                request.getUserId(),
                request.getTechnicianId(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getPriority(),
                request.getStatus(),
                request.getCreatedAt(),
                request.getUpdatedAt()
        );
    }
}
