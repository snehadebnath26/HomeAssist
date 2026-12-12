package com.homeassist.maintenanceservice.service;

import com.homeassist.maintenanceservice.client.UserServiceClient;
import com.homeassist.maintenanceservice.client.TechnicianServiceClient;
import com.homeassist.maintenanceservice.dto.AvailableTechnicianResponse;
import com.homeassist.maintenanceservice.dto.CreateMaintenanceRequest;
import com.homeassist.maintenanceservice.dto.MaintenanceRequestResponse;
import com.homeassist.maintenanceservice.dto.TechnicianJobAssignmentResponse;
import com.homeassist.maintenanceservice.entity.MaintenanceRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import com.homeassist.maintenanceservice.exception.MaintenanceRequestNotFoundException;
import com.homeassist.maintenanceservice.exception.MaintenanceStatusConflictException;
import com.homeassist.maintenanceservice.exception.TechnicianCandidateUnavailableException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceCommunicationException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceException;
import com.homeassist.maintenanceservice.repository.MaintenanceRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

@Service
@RequiredArgsConstructor
@Slf4j
public class MaintenanceService {
    private final MaintenanceRequestRepository maintenanceRequestRepository;
    private final Clock clock;
    private final UserServiceClient userServiceClient;
    private final TechnicianServiceClient technicianServiceClient;
    private final MaintenanceRequestReconciliationService reconciliationService;

    public MaintenanceRequestResponse create(CreateMaintenanceRequest request) {
        userServiceClient.validateResident(request.getUserId());

        Instant now = clock.instant();
        MaintenanceRequest maintenanceRequest = new MaintenanceRequest();
        maintenanceRequest.setUserId(request.getUserId());
        maintenanceRequest.setTitle(request.getTitle().trim());
        maintenanceRequest.setDescription(request.getDescription().trim());
        maintenanceRequest.setCategory(request.getCategory());
        maintenanceRequest.setPriority(request.getPriority());
        maintenanceRequest.setStatus(MaintenanceStatus.PENDING);
        maintenanceRequest.setCreatedAt(now);
        maintenanceRequest.setUpdatedAt(now);
        MaintenanceRequest savedRequest = maintenanceRequestRepository.save(maintenanceRequest);
        return assignTechnicianIfAvailable(savedRequest);
    }

    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponse> getAll() {
        return maintenanceRequestRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public MaintenanceRequestResponse getById(Long id) {
        return toResponse(findById(id));
    }

    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponse> getByUserId(Long userId) {
        return maintenanceRequestRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponse> getByTechnicianId(Long technicianId) {
        return maintenanceRequestRepository.findByTechnicianIdOrderByCreatedAtDesc(technicianId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public MaintenanceRequestResponse updateStatus(Long id, MaintenanceStatus status) {
        return switch (status) {
            case ACCEPTED -> accept(id);
            case IN_PROGRESS -> start(id);
            case COMPLETED -> complete(id);
            case PENDING, ASSIGNED, CANCELLED -> {
                MaintenanceRequest request = findById(id);
                if (request.getStatus() == status) {
                    yield toResponse(request);
                }
                throw invalidStatusTransition(request.getStatus(), status);
            }
        };
    }

    public MaintenanceRequestResponse updateStatus(
            Long id,
            MaintenanceStatus status,
            Long authenticatedTechnicianId
    ) {
        return switch (status) {
            case ACCEPTED -> accept(id, authenticatedTechnicianId);
            case IN_PROGRESS -> start(id, authenticatedTechnicianId);
            case COMPLETED -> complete(id, authenticatedTechnicianId);
            case PENDING, ASSIGNED, CANCELLED -> {
                MaintenanceRequest request = findById(id);
                requireAssignedTechnician(request, authenticatedTechnicianId);
                if (request.getStatus() == status) {
                    yield toResponse(request);
                }
                throw invalidStatusTransition(request.getStatus(), status);
            }
        };
    }

    @Transactional
    public MaintenanceRequestResponse assignTechnician(Long id, Long technicianId) {
        MaintenanceRequest maintenanceRequest = findById(id);
        maintenanceRequest.setTechnicianId(technicianId);
        maintenanceRequest.setStatus(MaintenanceStatus.ASSIGNED);
        maintenanceRequest.setUpdatedAt(clock.instant());
        return toResponse(maintenanceRequestRepository.save(maintenanceRequest));
    }

    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponse> getByStatus(MaintenanceStatus status) {
        return maintenanceRequestRepository.findByStatusOrderByCreatedAtDesc(status)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private MaintenanceRequest findById(Long id) {
        return maintenanceRequestRepository.findById(id)
                .orElseThrow(() -> new MaintenanceRequestNotFoundException(id));
    }

    private MaintenanceRequestResponse assignTechnicianIfAvailable(MaintenanceRequest request) {
        List<AvailableTechnicianResponse> candidates;
        try {
            candidates = technicianServiceClient.findAvailable(request.getCategory());
        } catch (TechnicianServiceException exception) {
            log.warn(
                    "Technician discovery failed for maintenance request {}; keeping it PENDING.",
                    request.getId(),
                    exception
            );
            return toResponse(request);
        }

        List<AvailableTechnicianResponse> orderedCandidates = candidates.stream()
                .filter(candidate -> candidate.id() != null
                        && candidate.available()
                        && candidate.skills() != null
                        && candidate.skills().contains(request.getCategory().name()))
                .sorted(Comparator.comparing(AvailableTechnicianResponse::id))
                .toList();

        if (orderedCandidates.isEmpty()) {
            log.info("No available technician found for maintenance request {}.", request.getId());
            return toResponse(request);
        }

        Set<Long> attemptedTechnicianIds = new HashSet<>();
        for (AvailableTechnicianResponse candidate : orderedCandidates) {
            Long technicianId = candidate.id();
            if (!attemptedTechnicianIds.add(technicianId)) {
                continue;
            }

            TechnicianJobAssignmentResponse assignment;
            try {
                assignment = technicianServiceClient.assignJob(technicianId, request.getId());
            } catch (TechnicianCandidateUnavailableException exception) {
                log.info(
                        "Technician {} became unavailable for maintenance request {}; trying the next candidate.",
                        technicianId,
                        request.getId()
                );
                continue;
            } catch (TechnicianServiceException exception) {
                log.warn(
                        "Technician assignment outcome is not confirmed for maintenance request {}; keeping it PENDING.",
                        request.getId(),
                        exception
                );
                break;
            }

            if (!confirmsAssignment(assignment, technicianId, request.getId())) {
                log.warn(
                        "Technician Service returned an unconfirmed assignment response for maintenance request {}; keeping it PENDING.",
                        request.getId()
                );
                break;
            }

            request.setTechnicianId(technicianId);
            request.setStatus(MaintenanceStatus.ASSIGNED);
            request.setUpdatedAt(clock.instant());
            return toResponse(maintenanceRequestRepository.save(request));
        }

        return toResponse(request);
    }

    private boolean confirmsAssignment(
            TechnicianJobAssignmentResponse assignment,
            Long technicianId,
            Long maintenanceRequestId
    ) {
        return assignment != null
                && maintenanceRequestId.equals(assignment.maintenanceRequestId())
                && technicianId.equals(assignment.technicianId())
                && "ASSIGNED".equals(assignment.status());
    }

    public MaintenanceRequestResponse accept(Long id) {
        return transition(
                id,
                MaintenanceStatus.ASSIGNED,
                MaintenanceStatus.ACCEPTED,
                technicianServiceClient::acceptJob,
                null
        );
    }

    public MaintenanceRequestResponse accept(Long id, Long authenticatedTechnicianId) {
        return transition(
                id,
                MaintenanceStatus.ASSIGNED,
                MaintenanceStatus.ACCEPTED,
                technicianServiceClient::acceptJob,
                authenticatedTechnicianId
        );
    }

    public MaintenanceRequestResponse start(Long id) {
        return transition(
                id,
                MaintenanceStatus.ACCEPTED,
                MaintenanceStatus.IN_PROGRESS,
                technicianServiceClient::startJob,
                null
        );
    }

    public MaintenanceRequestResponse start(Long id, Long authenticatedTechnicianId) {
        return transition(
                id,
                MaintenanceStatus.ACCEPTED,
                MaintenanceStatus.IN_PROGRESS,
                technicianServiceClient::startJob,
                authenticatedTechnicianId
        );
    }

    public MaintenanceRequestResponse complete(Long id) {
        return transition(
                id,
                MaintenanceStatus.IN_PROGRESS,
                MaintenanceStatus.COMPLETED,
                technicianServiceClient::completeJob,
                null
        );
    }

    public MaintenanceRequestResponse complete(Long id, Long authenticatedTechnicianId) {
        return transition(
                id,
                MaintenanceStatus.IN_PROGRESS,
                MaintenanceStatus.COMPLETED,
                technicianServiceClient::completeJob,
                authenticatedTechnicianId
        );
    }

    public MaintenanceRequestResponse reconcileCompletedJob(Long id, Long technicianId) {
        MaintenanceRequest request = findById(id);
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

        TechnicianJobAssignmentResponse job = technicianServiceClient.getJob(technicianId, id);
        if (job == null
                || !id.equals(job.maintenanceRequestId())
                || !technicianId.equals(job.technicianId())) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service returned a job response with mismatched identifiers."
            );
        }
        if (!"COMPLETED".equals(job.status())) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service did not confirm that the job is completed."
            );
        }
        return reconciliationService.applyVerifiedCompletion(id, technicianId, job);
    }

    public MaintenanceRequestResponse reconcileAssignedJob(Long id, Long technicianId) {
        MaintenanceRequest request = findById(id);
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

        TechnicianJobAssignmentResponse job = technicianServiceClient.getJob(technicianId, id);
        if (job == null
                || !id.equals(job.maintenanceRequestId())
                || !technicianId.equals(job.technicianId())) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service returned a job response with mismatched identifiers."
            );
        }
        if (!"ASSIGNED".equals(job.status())) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service did not confirm that the job is assigned."
            );
        }
        return reconciliationService.applyVerifiedAssignment(id, technicianId, job);
    }

    private MaintenanceRequestResponse transition(
            Long id,
            MaintenanceStatus expectedStatus,
            MaintenanceStatus targetStatus,
            BiFunction<Long, Long, TechnicianJobAssignmentResponse> technicianTransition,
            Long authenticatedTechnicianId
    ) {
        MaintenanceRequest request = findById(id);
        Long technicianId = request.getTechnicianId();
        if (authenticatedTechnicianId != null) {
            requireAssignedTechnician(request, authenticatedTechnicianId);
        }
        if (technicianId == null) {
            throw new MaintenanceStatusConflictException(
                    "The maintenance request has no assigned technician"
            );
        }
        if (request.getStatus() == targetStatus) {
            return toResponse(request);
        }
        if (request.getStatus() != expectedStatus) {
            throw invalidStatusTransition(request.getStatus(), targetStatus);
        }

        TechnicianJobAssignmentResponse job = technicianTransition.apply(technicianId, id);
        if (job == null
                || !id.equals(job.maintenanceRequestId())
                || !technicianId.equals(job.technicianId())
                || !targetStatus.name().equals(job.status())) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service did not confirm the requested job transition."
            );
        }

        request.setStatus(targetStatus);
        request.setUpdatedAt(clock.instant());
        return toResponse(maintenanceRequestRepository.save(request));
    }

    private void requireAssignedTechnician(MaintenanceRequest request, Long technicianId) {
        if (technicianId == null || request.getTechnicianId() == null
                || !technicianId.equals(request.getTechnicianId())) {
            throw new AccessDeniedException("This maintenance request is not assigned to the caller.");
        }
    }

    private MaintenanceStatusConflictException invalidStatusTransition(
            MaintenanceStatus currentStatus,
            MaintenanceStatus requestedStatus
    ) {
        return new MaintenanceStatusConflictException(
                "Cannot transition maintenance request from " + currentStatus + " to " + requestedStatus
        );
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
