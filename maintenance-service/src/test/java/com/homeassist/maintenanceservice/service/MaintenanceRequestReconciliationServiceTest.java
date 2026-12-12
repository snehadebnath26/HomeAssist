package com.homeassist.maintenanceservice.service;

import com.homeassist.maintenanceservice.dto.TechnicianJobAssignmentResponse;
import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.entity.MaintenancePriority;
import com.homeassist.maintenanceservice.entity.MaintenanceRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import com.homeassist.maintenanceservice.exception.MaintenanceRequestNotFoundException;
import com.homeassist.maintenanceservice.exception.MaintenanceStatusConflictException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceCommunicationException;
import com.homeassist.maintenanceservice.repository.MaintenanceRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.Clock;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceRequestReconciliationServiceTest {
    private static final Instant NOW = Instant.parse("2026-02-03T04:05:06Z");

    @Mock
    private MaintenanceRequestRepository maintenanceRequestRepository;

    @Mock
    private Clock clock;

    @InjectMocks
    private MaintenanceRequestReconciliationService reconciliationService;

    @Test
    void appliesVerifiedAssignmentToPendingRequest() {
        MaintenanceRequest request = request(MaintenanceStatus.PENDING);
        request.setId(4L);
        request.setTechnicianId(null);
        when(maintenanceRequestRepository.findById(4L)).thenReturn(Optional.of(request));
        when(clock.instant()).thenReturn(NOW);

        var result = reconciliationService.applyVerifiedAssignment(4L, 1L, assignedJob());

        assertEquals(MaintenanceStatus.ASSIGNED, result.status());
        assertEquals(1L, result.technicianId());
        assertEquals(NOW, result.updatedAt());
        assertEquals(MaintenanceStatus.ASSIGNED, request.getStatus());
        assertEquals(1L, request.getTechnicianId());
        verify(maintenanceRequestRepository, never()).save(request);
    }

    @Test
    void repeatedAssignmentReconciliationIsIdempotent() {
        MaintenanceRequest request = request(MaintenanceStatus.ASSIGNED);
        request.setId(4L);
        Instant previousUpdatedAt = request.getUpdatedAt();
        when(maintenanceRequestRepository.findById(4L)).thenReturn(Optional.of(request));

        var result = reconciliationService.applyVerifiedAssignment(4L, 2L, assignedJobFor(2L));

        assertEquals(MaintenanceStatus.ASSIGNED, result.status());
        assertEquals(previousUpdatedAt, result.updatedAt());
        verify(clock, never()).instant();
        verify(maintenanceRequestRepository, never()).save(request);
    }

    @Test
    void rejectsUnverifiedAssignmentResponse() {
        assertThrows(
                TechnicianServiceCommunicationException.class,
                () -> reconciliationService.applyVerifiedAssignment(
                        4L,
                        1L,
                        new TechnicianJobAssignmentResponse(21L, 4L, 1L, "ACCEPTED", null, null)
                )
        );

        verify(maintenanceRequestRepository, never()).findById(4L);
        verify(clock, never()).instant();
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void assignmentReconciliationDoesNotReplaceConflictingLocalTechnician() {
        MaintenanceRequest request = request(MaintenanceStatus.PENDING);
        request.setId(4L);
        request.setTechnicianId(9L);
        when(maintenanceRequestRepository.findById(4L)).thenReturn(Optional.of(request));

        assertThrows(
                MaintenanceStatusConflictException.class,
                () -> reconciliationService.applyVerifiedAssignment(4L, 1L, assignedJob())
        );

        assertEquals(9L, request.getTechnicianId());
        assertEquals(MaintenanceStatus.PENDING, request.getStatus());
        verify(clock, never()).instant();
        verify(maintenanceRequestRepository, never()).save(request);
    }

    @Test
    void updatesLoadedRequestWithoutSavingDetachedEntity() {
        MaintenanceRequest request = request(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        when(clock.instant()).thenReturn(NOW);

        var result = reconciliationService.applyVerifiedCompletion(5L, 2L, completedJob());

        assertEquals(MaintenanceStatus.COMPLETED, result.status());
        assertEquals(NOW, result.updatedAt());
        assertEquals(MaintenanceStatus.COMPLETED, request.getStatus());
        verify(maintenanceRequestRepository, never()).save(request);
    }

    @Test
    void repeatedReconciliationDoesNotChangeCompletedRequest() {
        MaintenanceRequest request = request(MaintenanceStatus.COMPLETED);
        Instant previousUpdatedAt = request.getUpdatedAt();
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));

        var result = reconciliationService.applyVerifiedCompletion(5L, 2L, completedJob());

        assertEquals(MaintenanceStatus.COMPLETED, result.status());
        assertEquals(previousUpdatedAt, result.updatedAt());
        verify(clock, never()).instant();
        verify(maintenanceRequestRepository, never()).save(request);
    }

    @Test
    void missingRequestIsNotUpdated() {
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(
                MaintenanceRequestNotFoundException.class,
                () -> reconciliationService.applyVerifiedCompletion(5L, 2L, completedJob())
        );

        verify(clock, never()).instant();
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void assignmentMismatchIsRejected() {
        MaintenanceRequest request = request(MaintenanceStatus.ASSIGNED);
        request.setTechnicianId(99L);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));

        assertThrows(
                MaintenanceStatusConflictException.class,
                () -> reconciliationService.applyVerifiedCompletion(5L, 2L, completedJob())
        );

        verify(clock, never()).instant();
        verify(maintenanceRequestRepository, never()).save(request);
    }

    @Test
    void updateRunsInATransaction() throws ReflectiveOperationException {
        Method method = MaintenanceRequestReconciliationService.class.getMethod(
                "applyVerifiedCompletion",
                Long.class,
                Long.class,
                TechnicianJobAssignmentResponse.class
        );

        assertTrue(method.isAnnotationPresent(Transactional.class));
    }

    private TechnicianJobAssignmentResponse completedJob() {
        return new TechnicianJobAssignmentResponse(21L, 5L, 2L, "COMPLETED", null, null);
    }

    private TechnicianJobAssignmentResponse assignedJob() {
        return assignedJobFor(1L);
    }

    private TechnicianJobAssignmentResponse assignedJobFor(Long technicianId) {
        return new TechnicianJobAssignmentResponse(21L, 4L, technicianId, "ASSIGNED", null, null);
    }

    private MaintenanceRequest request(MaintenanceStatus status) {
        MaintenanceRequest request = new MaintenanceRequest();
        request.setId(5L);
        request.setUserId(7L);
        request.setTechnicianId(2L);
        request.setTitle("Leaking sink");
        request.setDescription("Water is leaking under the sink.");
        request.setCategory(MaintenanceCategory.PLUMBING);
        request.setPriority(MaintenancePriority.HIGH);
        request.setStatus(status);
        request.setCreatedAt(NOW.minusSeconds(30));
        request.setUpdatedAt(NOW.minusSeconds(10));
        return request;
    }
}
