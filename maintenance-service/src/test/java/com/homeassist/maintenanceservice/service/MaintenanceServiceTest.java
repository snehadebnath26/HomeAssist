package com.homeassist.maintenanceservice.service;

import com.homeassist.maintenanceservice.client.TechnicianServiceClient;
import com.homeassist.maintenanceservice.client.UserServiceClient;
import com.homeassist.maintenanceservice.dto.AvailableTechnicianResponse;
import com.homeassist.maintenanceservice.dto.CreateMaintenanceRequest;
import com.homeassist.maintenanceservice.dto.MaintenanceRequestResponse;
import com.homeassist.maintenanceservice.dto.TechnicianJobAssignmentResponse;
import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.entity.MaintenancePriority;
import com.homeassist.maintenanceservice.entity.MaintenanceRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import com.homeassist.maintenanceservice.exception.MaintenanceRequestNotFoundException;
import com.homeassist.maintenanceservice.exception.MaintenanceStatusConflictException;
import com.homeassist.maintenanceservice.exception.ResidentNotFoundException;
import com.homeassist.maintenanceservice.exception.TechnicianAssignmentConflictException;
import com.homeassist.maintenanceservice.exception.TechnicianAssignmentNotFoundException;
import com.homeassist.maintenanceservice.exception.TechnicianCandidateUnavailableException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceCommunicationException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceUnavailableException;
import com.homeassist.maintenanceservice.exception.UserServiceUnavailableException;
import com.homeassist.maintenanceservice.repository.MaintenanceRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceServiceTest {
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    @Mock
    private MaintenanceRequestRepository maintenanceRequestRepository;

    @Mock
    private Clock clock;

    @Mock
    private UserServiceClient userServiceClient;

    @Mock
    private TechnicianServiceClient technicianServiceClient;

    @Mock
    private MaintenanceRequestReconciliationService reconciliationService;

    @InjectMocks
    private MaintenanceService maintenanceService;

    @Test
    void createKeepsRequestPendingWhenNoTechnicianIsAvailable() {
        when(clock.instant()).thenReturn(NOW);
        CreateMaintenanceRequest request = new CreateMaintenanceRequest();
        request.setUserId(7L);
        request.setTitle(" Leaking sink ");
        request.setDescription(" Water is leaking under the sink. ");
        request.setCategory(MaintenanceCategory.PLUMBING);
        request.setPriority(MaintenancePriority.HIGH);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING)).thenReturn(List.of());
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    saved.setId(11L);
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertEquals(11L, result.id());
        assertEquals(7L, result.userId());
        assertNull(result.technicianId());
        assertEquals("Leaking sink", result.title());
        assertEquals(MaintenanceStatus.PENDING, result.status());
        assertEquals(NOW, result.createdAt());
        assertEquals(NOW, result.updatedAt());

        var callOrder = inOrder(userServiceClient, maintenanceRequestRepository);
        callOrder.verify(userServiceClient).validateResident(7L);
        callOrder.verify(maintenanceRequestRepository).save(any(MaintenanceRequest.class));
        verify(technicianServiceClient).findAvailable(MaintenanceCategory.PLUMBING);
        verify(technicianServiceClient, never()).assignJob(any(), any());
        verify(maintenanceRequestRepository, times(1)).save(any(MaintenanceRequest.class));
    }

    @Test
    void createAssignsTheLowestIdTechnicianOnlyAfterAssignmentIsConfirmed() {
        when(clock.instant()).thenReturn(NOW);
        CreateMaintenanceRequest request = createRequest(7L);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING)).thenReturn(List.of(
                candidate(9L, true, "PLUMBING"),
                candidate(3L, true, "PLUMBING")
        ));
        when(technicianServiceClient.assignJob(3L, 11L)).thenReturn(assignment(3L, 11L));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    if (saved.getId() == null) {
                        saved.setId(11L);
                    }
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertEquals(3L, result.technicianId());
        assertEquals(MaintenanceStatus.ASSIGNED, result.status());
        assertEquals(NOW, result.updatedAt());
        verify(technicianServiceClient).assignJob(3L, 11L);
        verify(technicianServiceClient, never()).assignJob(9L, 11L);
        verify(maintenanceRequestRepository, times(2)).save(any(MaintenanceRequest.class));
    }

    @ParameterizedTest
    @EnumSource(MaintenanceCategory.class)
    void createMatchesTechnicianSkillForEveryMaintenanceCategory(MaintenanceCategory category) {
        when(clock.instant()).thenReturn(NOW);
        CreateMaintenanceRequest request = createRequest(7L);
        request.setCategory(category);
        when(technicianServiceClient.findAvailable(category))
                .thenReturn(List.of(candidate(3L, true, category.name())));
        when(technicianServiceClient.assignJob(3L, 11L)).thenReturn(assignment(3L, 11L));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    if (saved.getId() == null) {
                        saved.setId(11L);
                    }
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertEquals(category, result.category());
        assertEquals(3L, result.technicianId());
        assertEquals(MaintenanceStatus.ASSIGNED, result.status());
        verify(technicianServiceClient).findAvailable(category);
        verify(technicianServiceClient).assignJob(3L, 11L);
    }

    @ParameterizedTest
    @EnumSource(MaintenancePriority.class)
    void createPreservesPriorityInSavedEntityAndResponse(MaintenancePriority priority) {
        when(clock.instant()).thenReturn(NOW);
        CreateMaintenanceRequest request = createRequest(7L);
        request.setPriority(priority);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING)).thenReturn(List.of());
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    saved.setId(11L);
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        org.mockito.ArgumentCaptor<MaintenanceRequest> savedRequest =
                org.mockito.ArgumentCaptor.forClass(MaintenanceRequest.class);
        verify(maintenanceRequestRepository).save(savedRequest.capture());
        assertEquals(priority, savedRequest.getValue().getPriority());
        assertEquals(priority, result.priority());
    }

    @Test
    void createKeepsRequestPendingWhenTechnicianServiceIsUnavailableDuringDiscovery() {
        CreateMaintenanceRequest request = createRequest(7L);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING))
                .thenThrow(new TechnicianServiceUnavailableException("Connection failed.", null));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    saved.setId(11L);
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertPending(result);
        verify(maintenanceRequestRepository, times(1)).save(any(MaintenanceRequest.class));
        verify(technicianServiceClient, never()).assignJob(any(), any());
    }

    @Test
    void createKeepsRequestPendingWhenAssignmentOutcomeIsUnavailableOrUncertain() {
        CreateMaintenanceRequest request = createRequest(7L);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING))
                .thenReturn(List.of(candidate(3L, true, "PLUMBING"), candidate(9L, true, "PLUMBING")));
        when(technicianServiceClient.assignJob(3L, 11L))
                .thenThrow(new TechnicianServiceUnavailableException("Service unavailable.", null));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    saved.setId(11L);
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertPending(result);
        verify(technicianServiceClient).assignJob(3L, 11L);
        verify(technicianServiceClient, never()).assignJob(9L, 11L);
        verify(maintenanceRequestRepository, times(1)).save(any(MaintenanceRequest.class));
    }

    @Test
    void createDoesNotTryAnotherTechnicianAfterAnAmbiguousConflict() {
        CreateMaintenanceRequest request = createRequest(7L);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING))
                .thenReturn(List.of(candidate(3L, true, "PLUMBING"), candidate(9L, true, "PLUMBING")));
        when(technicianServiceClient.assignJob(3L, 11L))
                .thenThrow(new TechnicianAssignmentConflictException("Uncertain conflict.", null));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    saved.setId(11L);
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertPending(result);
        verify(technicianServiceClient).assignJob(3L, 11L);
        verify(technicianServiceClient, never()).assignJob(9L, 11L);
        verify(maintenanceRequestRepository, times(1)).save(any(MaintenanceRequest.class));
    }

    @Test
    void createTriesNextCandidateOnlyWhenConflictConfirmsTechnicianWasUnavailable() {
        CreateMaintenanceRequest request = createRequest(7L);
        when(clock.instant()).thenReturn(NOW);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING))
                .thenReturn(List.of(candidate(3L, true, "PLUMBING"), candidate(9L, true, "PLUMBING")));
        when(technicianServiceClient.assignJob(3L, 11L))
                .thenThrow(new TechnicianCandidateUnavailableException("Unavailable.", null));
        when(technicianServiceClient.assignJob(9L, 11L)).thenReturn(assignment(9L, 11L));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    if (saved.getId() == null) {
                        saved.setId(11L);
                    }
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertEquals(9L, result.technicianId());
        assertEquals(MaintenanceStatus.ASSIGNED, result.status());
        verify(technicianServiceClient).assignJob(3L, 11L);
        verify(technicianServiceClient).assignJob(9L, 11L);
        verify(maintenanceRequestRepository, times(2)).save(any(MaintenanceRequest.class));
    }

    @Test
    void createKeepsRequestPendingWhenAssignmentReturnsNotFound() {
        CreateMaintenanceRequest request = createRequest(7L);
        when(technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING))
                .thenReturn(List.of(candidate(3L, true, "PLUMBING"), candidate(9L, true, "PLUMBING")));
        when(technicianServiceClient.assignJob(3L, 11L))
                .thenThrow(new TechnicianAssignmentNotFoundException("Missing.", null));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> {
                    MaintenanceRequest saved = invocation.getArgument(0);
                    saved.setId(11L);
                    return saved;
                });

        MaintenanceRequestResponse result = maintenanceService.create(request);

        assertPending(result);
        verify(technicianServiceClient).assignJob(3L, 11L);
        verify(technicianServiceClient, never()).assignJob(9L, 11L);
        verify(maintenanceRequestRepository, times(1)).save(any(MaintenanceRequest.class));
    }

    @Test
    void createDoesNotSaveWhenResidentDoesNotExist() {
        CreateMaintenanceRequest request = new CreateMaintenanceRequest();
        request.setUserId(404L);
        doThrow(new ResidentNotFoundException(404L))
                .when(userServiceClient).validateResident(404L);

        assertThrows(ResidentNotFoundException.class, () -> maintenanceService.create(request));
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
        verify(technicianServiceClient, never()).findAvailable(any());
    }

    @Test
    void createDoesNotSaveWhenUserServiceIsUnavailable() {
        CreateMaintenanceRequest request = new CreateMaintenanceRequest();
        request.setUserId(7L);
        doThrow(new UserServiceUnavailableException("User Service is unavailable."))
                .when(userServiceClient).validateResident(7L);

        assertThrows(UserServiceUnavailableException.class, () -> maintenanceService.create(request));
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void updateStatusChangesStatusAndTimestamp() {
        when(clock.instant()).thenReturn(NOW);
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ACCEPTED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.startJob(2L, 11L)).thenReturn(jobResponse(11L, 2L, "IN_PROGRESS"));
        when(maintenanceRequestRepository.save(request)).thenReturn(request);

        MaintenanceRequestResponse result =
                maintenanceService.updateStatus(11L, MaintenanceStatus.IN_PROGRESS);

        assertEquals(MaintenanceStatus.IN_PROGRESS, result.status());
        assertEquals(NOW, result.updatedAt());
        verify(technicianServiceClient).startJob(2L, 11L);
    }

    @Test
    void acceptsAssignedMaintenanceRequestAfterTechnicianConfirms() {
        when(clock.instant()).thenReturn(NOW);
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.acceptJob(2L, 11L)).thenReturn(jobResponse(11L, 2L, "ACCEPTED"));
        when(maintenanceRequestRepository.save(request)).thenReturn(request);

        MaintenanceRequestResponse result = maintenanceService.accept(11L, 2L);

        assertEquals(MaintenanceStatus.ACCEPTED, result.status());
        assertEquals(NOW, result.updatedAt());
        verify(maintenanceRequestRepository).save(request);
    }

    @Test
    void technicianCannotTransitionARequestAssignedToSomeoneElse() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));

        assertThrows(AccessDeniedException.class, () -> maintenanceService.accept(11L, 99L));

        verify(technicianServiceClient, never()).acceptJob(any(), any());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void startsAcceptedMaintenanceRequestAfterTechnicianConfirms() {
        when(clock.instant()).thenReturn(NOW);
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ACCEPTED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.startJob(2L, 11L)).thenReturn(jobResponse(11L, 2L, "IN_PROGRESS"));
        when(maintenanceRequestRepository.save(request)).thenReturn(request);

        MaintenanceRequestResponse result = maintenanceService.start(11L);

        assertEquals(MaintenanceStatus.IN_PROGRESS, result.status());
        verify(maintenanceRequestRepository).save(request);
    }

    @Test
    void completesInProgressMaintenanceRequestAfterTechnicianConfirms() {
        when(clock.instant()).thenReturn(NOW);
        MaintenanceRequest request = existingRequest(MaintenanceStatus.IN_PROGRESS);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.completeJob(2L, 11L)).thenReturn(jobResponse(11L, 2L, "COMPLETED"));
        when(maintenanceRequestRepository.save(request)).thenReturn(request);

        MaintenanceRequestResponse result = maintenanceService.complete(11L);

        assertEquals(MaintenanceStatus.COMPLETED, result.status());
        verify(maintenanceRequestRepository).save(request);
    }

    @Test
    void rejectsSkippedTransitionBeforeCallingTechnicianService() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));

        assertThrows(MaintenanceStatusConflictException.class, () -> maintenanceService.start(11L));

        verify(technicianServiceClient, never()).startJob(any(), any());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void repeatedSameStateTransitionReturnsExistingResponseWithoutRemoteCall() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ACCEPTED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));

        MaintenanceRequestResponse result = maintenanceService.accept(11L);

        assertEquals(MaintenanceStatus.ACCEPTED, result.status());
        verify(technicianServiceClient, never()).acceptJob(any(), any());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void rejectsMissingTechnicianAssignmentBeforeCallingTechnicianService() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        request.setTechnicianId(null);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));

        assertThrows(MaintenanceStatusConflictException.class, () -> maintenanceService.accept(11L));

        verify(technicianServiceClient, never()).acceptJob(any(), any());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void missingRequestRaisesNotFoundBeforeLifecycleCall() {
        when(maintenanceRequestRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(MaintenanceRequestNotFoundException.class, () -> maintenanceService.accept(404L));

        verify(technicianServiceClient, never()).acceptJob(any(), any());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void leavesLocalStatusUnchangedWhenTechnicianServiceReturnsAnError() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.IN_PROGRESS);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.completeJob(2L, 11L))
                .thenThrow(new TechnicianAssignmentConflictException("Transition rejected.", null));

        assertThrows(TechnicianAssignmentConflictException.class, () -> maintenanceService.complete(11L));

        assertEquals(MaintenanceStatus.IN_PROGRESS, request.getStatus());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void leavesLocalStatusUnchangedWhenTechnicianServiceIsUnavailable() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.acceptJob(2L, 11L))
                .thenThrow(new TechnicianServiceUnavailableException("Connection failed.", null));

        assertThrows(TechnicianServiceUnavailableException.class, () -> maintenanceService.accept(11L));

        assertEquals(MaintenanceStatus.ASSIGNED, request.getStatus());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void rejectsMismatchedTechnicianInTransitionResponseWithoutSaving() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.acceptJob(2L, 11L)).thenReturn(jobResponse(11L, 99L, "ACCEPTED"));

        assertThrows(TechnicianServiceCommunicationException.class, () -> maintenanceService.accept(11L));

        assertEquals(MaintenanceStatus.ASSIGNED, request.getStatus());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void rejectsMismatchedMaintenanceRequestInTransitionResponseWithoutSaving() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.acceptJob(2L, 11L)).thenReturn(jobResponse(12L, 2L, "ACCEPTED"));

        assertThrows(TechnicianServiceCommunicationException.class, () -> maintenanceService.accept(11L));

        assertEquals(MaintenanceStatus.ASSIGNED, request.getStatus());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void rejectsMismatchedJobStatusInTransitionResponseWithoutSaving() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        when(maintenanceRequestRepository.findById(11L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.acceptJob(2L, 11L)).thenReturn(jobResponse(11L, 2L, "IN_PROGRESS"));

        assertThrows(TechnicianServiceCommunicationException.class, () -> maintenanceService.accept(11L));

        assertEquals(MaintenanceStatus.ASSIGNED, request.getStatus());
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void reconcilesOnlyAfterRemoteJobConfirmsCompletionAndIdentifiers() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        request.setId(5L);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.getJob(2L, 5L)).thenReturn(jobResponse(5L, 2L, "COMPLETED"));
        when(reconciliationService.applyVerifiedCompletion(
                5L,
                2L,
                jobResponse(5L, 2L, "COMPLETED")
        )).thenReturn(responseFor(request, MaintenanceStatus.COMPLETED, NOW));

        MaintenanceRequestResponse result = maintenanceService.reconcileCompletedJob(5L, 2L);

        assertEquals(MaintenanceStatus.COMPLETED, result.status());
        assertEquals(NOW, result.updatedAt());
        verify(technicianServiceClient).getJob(2L, 5L);
        verify(technicianServiceClient, never()).completeJob(any(), any());
        verify(reconciliationService).applyVerifiedCompletion(
                5L,
                2L,
                jobResponse(5L, 2L, "COMPLETED")
        );
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void reconcilesAlreadyCompletedRequestIdempotentlyAfterRemoteVerification() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.COMPLETED);
        request.setId(5L);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        TechnicianJobAssignmentResponse job = jobResponse(5L, 2L, "COMPLETED");
        when(technicianServiceClient.getJob(2L, 5L)).thenReturn(job);
        when(reconciliationService.applyVerifiedCompletion(5L, 2L, job))
                .thenReturn(responseFor(request, MaintenanceStatus.COMPLETED, request.getUpdatedAt()));

        MaintenanceRequestResponse result = maintenanceService.reconcileCompletedJob(5L, 2L);

        assertEquals(MaintenanceStatus.COMPLETED, result.status());
        verify(technicianServiceClient).getJob(2L, 5L);
        verify(technicianServiceClient, never()).acceptJob(any(), any());
        verify(technicianServiceClient, never()).startJob(any(), any());
        verify(technicianServiceClient, never()).completeJob(any(), any());
        verify(reconciliationService).applyVerifiedCompletion(5L, 2L, job);
    }

    @Test
    void propagatesOptimisticLockFailuresAfterRemoteVerification() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        request.setId(5L);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        TechnicianJobAssignmentResponse job = jobResponse(5L, 2L, "COMPLETED");
        when(technicianServiceClient.getJob(2L, 5L)).thenReturn(job);
        when(reconciliationService.applyVerifiedCompletion(5L, 2L, job))
                .thenThrow(new OptimisticLockingFailureException("Concurrent update"));

        assertThrows(
                OptimisticLockingFailureException.class,
                () -> maintenanceService.reconcileCompletedJob(5L, 2L)
        );

        verify(reconciliationService).applyVerifiedCompletion(5L, 2L, job);
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void rejectsReconciliationWhenRemoteTechnicianIdDoesNotMatch() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        request.setId(5L);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.getJob(2L, 5L)).thenReturn(jobResponse(5L, 99L, "COMPLETED"));

        assertThrows(
                TechnicianServiceCommunicationException.class,
                () -> maintenanceService.reconcileCompletedJob(5L, 2L)
        );
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void rejectsReconciliationWhenRemoteRequestIdDoesNotMatch() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        request.setId(5L);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.getJob(2L, 5L)).thenReturn(jobResponse(6L, 2L, "COMPLETED"));

        assertThrows(
                TechnicianServiceCommunicationException.class,
                () -> maintenanceService.reconcileCompletedJob(5L, 2L)
        );
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void rejectsReconciliationWhenRemoteJobIsNotCompleted() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.ASSIGNED);
        request.setId(5L);
        when(maintenanceRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.getJob(2L, 5L)).thenReturn(jobResponse(5L, 2L, "IN_PROGRESS"));

        assertThrows(
                TechnicianServiceCommunicationException.class,
                () -> maintenanceService.reconcileCompletedJob(5L, 2L)
        );
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
        verify(reconciliationService, never()).applyVerifiedCompletion(any(), any(), any());
    }

    @Test
    void reconcilesAssignmentOnlyAfterRemoteJobConfirmsTechnicianAndRequest() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.PENDING);
        request.setId(4L);
        request.setTechnicianId(null);
        TechnicianJobAssignmentResponse job = jobResponse(4L, 1L, "ASSIGNED");
        when(maintenanceRequestRepository.findById(4L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.getJob(1L, 4L)).thenReturn(job);
        when(reconciliationService.applyVerifiedAssignment(4L, 1L, job))
                .thenReturn(responseFor(request, MaintenanceStatus.ASSIGNED, NOW));

        MaintenanceRequestResponse result = maintenanceService.reconcileAssignedJob(4L, 1L);

        assertEquals(MaintenanceStatus.ASSIGNED, result.status());
        verify(technicianServiceClient).getJob(1L, 4L);
        verify(reconciliationService).applyVerifiedAssignment(4L, 1L, job);
        verify(maintenanceRequestRepository, never()).save(any(MaintenanceRequest.class));
    }

    @Test
    void refusesAssignmentReconciliationWhenLocalTechnicianConflicts() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.PENDING);
        request.setId(4L);
        request.setTechnicianId(2L);
        when(maintenanceRequestRepository.findById(4L)).thenReturn(Optional.of(request));

        assertThrows(
                MaintenanceStatusConflictException.class,
                () -> maintenanceService.reconcileAssignedJob(4L, 1L)
        );
        verify(technicianServiceClient, never()).getJob(any(), any());
        verify(reconciliationService, never()).applyVerifiedAssignment(any(), any(), any());
    }

    @Test
    void refusesAssignmentReconciliationWhenRemoteJobDoesNotConfirmAssignment() {
        MaintenanceRequest request = existingRequest(MaintenanceStatus.PENDING);
        request.setId(4L);
        request.setTechnicianId(null);
        when(maintenanceRequestRepository.findById(4L)).thenReturn(Optional.of(request));
        when(technicianServiceClient.getJob(1L, 4L)).thenReturn(jobResponse(4L, 1L, "ACCEPTED"));

        assertThrows(
                TechnicianServiceCommunicationException.class,
                () -> maintenanceService.reconcileAssignedJob(4L, 1L)
        );
        verify(reconciliationService, never()).applyVerifiedAssignment(any(), any(), any());
    }

    private MaintenanceRequestResponse responseFor(
            MaintenanceRequest request,
            MaintenanceStatus status,
            Instant updatedAt
    ) {
        return new MaintenanceRequestResponse(
                request.getId(),
                request.getUserId(),
                request.getTechnicianId(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getPriority(),
                status,
                request.getCreatedAt(),
                updatedAt
        );
    }

    @Test
    void missingRequestRaisesNotFound() {
        when(maintenanceRequestRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(
                MaintenanceRequestNotFoundException.class,
                () -> maintenanceService.getById(404L)
        );
        assertThrows(
                MaintenanceRequestNotFoundException.class,
                () -> maintenanceService.reconcileCompletedJob(404L, 2L)
        );
        verify(technicianServiceClient, never()).getJob(any(), any());
        verify(reconciliationService, never()).applyVerifiedCompletion(any(), any(), any());
    }

    private MaintenanceRequest existingRequest(MaintenanceStatus status) {
        MaintenanceRequest request = new MaintenanceRequest();
        request.setId(11L);
        request.setUserId(7L);
        request.setTechnicianId(2L);
        request.setTitle("Leaking sink");
        request.setDescription("Water is leaking under the sink.");
        request.setCategory(MaintenanceCategory.PLUMBING);
        request.setPriority(MaintenancePriority.HIGH);
        request.setStatus(status);
        request.setCreatedAt(NOW.minusSeconds(30));
        request.setUpdatedAt(NOW.minusSeconds(30));
        return request;
    }

    private CreateMaintenanceRequest createRequest(Long userId) {
        CreateMaintenanceRequest request = new CreateMaintenanceRequest();
        request.setUserId(userId);
        request.setTitle(" Leaking sink ");
        request.setDescription(" Water is leaking under the sink. ");
        request.setCategory(MaintenanceCategory.PLUMBING);
        request.setPriority(MaintenancePriority.HIGH);
        return request;
    }

    private AvailableTechnicianResponse candidate(Long id, boolean available, String... skills) {
        return new AvailableTechnicianResponse(id, Set.of(skills), available);
    }

    private TechnicianJobAssignmentResponse assignment(Long technicianId, Long maintenanceRequestId) {
        return new TechnicianJobAssignmentResponse(
                14L,
                maintenanceRequestId,
                technicianId,
                "ASSIGNED",
                NOW,
                NOW
        );
    }

    private TechnicianJobAssignmentResponse jobResponse(
            Long maintenanceRequestId,
            Long technicianId,
            String status
    ) {
        return new TechnicianJobAssignmentResponse(
                14L,
                maintenanceRequestId,
                technicianId,
                status,
                NOW,
                NOW
        );
    }

    private void assertPending(MaintenanceRequestResponse response) {
        assertEquals(MaintenanceStatus.PENDING, response.status());
        assertNull(response.technicianId());
    }
}
