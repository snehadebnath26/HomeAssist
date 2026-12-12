package com.homeassist.maintenanceservice.controller;

import com.homeassist.maintenanceservice.dto.MaintenanceRequestResponse;
import com.homeassist.maintenanceservice.dto.CreateMaintenanceRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.entity.MaintenancePriority;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import com.homeassist.maintenanceservice.exception.GlobalExceptionHandler;
import com.homeassist.maintenanceservice.exception.MaintenanceRequestNotFoundException;
import com.homeassist.maintenanceservice.exception.MaintenanceStatusConflictException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceCommunicationException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceUnavailableException;
import com.homeassist.maintenanceservice.service.MaintenanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MaintenanceControllerTest {
    @Mock
    private MaintenanceService maintenanceService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        Jwt adminJwt = Jwt.withTokenValue("test-admin")
                .header("alg", "RS256")
                .subject("9001")
                .issuedAt(Instant.parse("2026-01-02T03:04:05Z"))
                .expiresAt(Instant.parse("2026-01-02T03:19:05Z"))
                .claim("iss", "homeassist-auth")
                .claim("principalId", null)
                .claim("role", "ADMIN")
                .claim("principalType", "ADMIN")
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(adminJwt));
        MaintenanceController controller = new MaintenanceController(maintenanceService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @EnumSource(MaintenancePriority.class)
    void createAcceptsAndReturnsEveryPriority(MaintenancePriority priority) throws Exception {
        when(maintenanceService.create(any(CreateMaintenanceRequest.class))).thenAnswer(invocation -> {
            CreateMaintenanceRequest request = invocation.getArgument(0);
            return createResponse(request.getPriority());
        });

        mockMvc.perform(post("/api/maintenance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 7,
                                  "title": "Leaking sink",
                                  "description": "Water is leaking.",
                                  "category": "PLUMBING",
                                  "priority": "%s"
                                }
                                """.formatted(priority.name())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value(priority.name()));

        org.mockito.ArgumentCaptor<CreateMaintenanceRequest> request =
                org.mockito.ArgumentCaptor.forClass(CreateMaintenanceRequest.class);
        verify(maintenanceService).create(request.capture());
        assertEquals(priority, request.getValue().getPriority());
    }

    @Test
    void reconcileCompletionDelegatesAndReturnsMaintenanceResponse() throws Exception {
        when(maintenanceService.reconcileCompletedJob(5L, 2L)).thenReturn(completedRequestResponse());

        mockMvc.perform(put("/api/maintenance/5/reconcile-completion").param("technicianId", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.technicianId").value(2))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(maintenanceService).reconcileCompletedJob(5L, 2L);
    }

    @Test
    void reconcileAssignmentDelegatesOnlyAfterAdminAuthentication() throws Exception {
        when(maintenanceService.reconcileAssignedJob(4L, 1L)).thenReturn(assignedRequestResponse());

        mockMvc.perform(put("/api/maintenance/4/reconcile-assignment").param("technicianId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.technicianId").value(1))
                .andExpect(jsonPath("$.status").value("ASSIGNED"));

        verify(maintenanceService).reconcileAssignedJob(4L, 1L);
    }

    @Test
    void reconcileCompletionReturns404WhenRequestOrRemoteJobIsMissing() throws Exception {
        when(maintenanceService.reconcileCompletedJob(5L, 2L))
                .thenThrow(new MaintenanceRequestNotFoundException(5L));

        mockMvc.perform(put("/api/maintenance/5/reconcile-completion").param("technicianId", "2"))
                .andExpect(status().isNotFound());

        verify(maintenanceService).reconcileCompletedJob(5L, 2L);
    }

    @Test
    void reconcileCompletionReturns409WhenReconciliationIsRejected() throws Exception {
        when(maintenanceService.reconcileCompletedJob(5L, 2L))
                .thenThrow(new MaintenanceStatusConflictException("Technician does not match."));

        mockMvc.perform(put("/api/maintenance/5/reconcile-completion").param("technicianId", "2"))
                .andExpect(status().isConflict());

        verify(maintenanceService).reconcileCompletedJob(5L, 2L);
    }

    @Test
    void reconcileCompletionReturns502ForAnUnconfirmedRemoteResponse() throws Exception {
        when(maintenanceService.reconcileCompletedJob(5L, 2L))
                .thenThrow(new TechnicianServiceCommunicationException("Remote response did not match."));

        mockMvc.perform(put("/api/maintenance/5/reconcile-completion").param("technicianId", "2"))
                .andExpect(status().isBadGateway());

        verify(maintenanceService).reconcileCompletedJob(5L, 2L);
    }

    @Test
    void reconcileCompletionReturns503WhenTechnicianServiceIsUnavailable() throws Exception {
        when(maintenanceService.reconcileCompletedJob(5L, 2L))
                .thenThrow(new TechnicianServiceUnavailableException("Service unavailable.", null));

        mockMvc.perform(put("/api/maintenance/5/reconcile-completion").param("technicianId", "2"))
                .andExpect(status().isServiceUnavailable());

        verify(maintenanceService).reconcileCompletedJob(5L, 2L);
    }

    @Test
    void reconcileCompletionReturns409ForAnOptimisticLockConflict() throws Exception {
        when(maintenanceService.reconcileCompletedJob(5L, 2L))
                .thenThrow(new OptimisticLockingFailureException("Concurrent update"));

        mockMvc.perform(put("/api/maintenance/5/reconcile-completion").param("technicianId", "2"))
                .andExpect(status().isConflict());

        verify(maintenanceService).reconcileCompletedJob(5L, 2L);
    }

    private MaintenanceRequestResponse completedRequestResponse() {
        Instant now = Instant.parse("2026-01-02T03:04:05Z");
        return new MaintenanceRequestResponse(
                5L,
                7L,
                2L,
                "Leaking sink",
                "Water is leaking under the sink.",
                MaintenanceCategory.PLUMBING,
                MaintenancePriority.HIGH,
                MaintenanceStatus.COMPLETED,
                now,
                now
        );
    }

    private MaintenanceRequestResponse assignedRequestResponse() {
        Instant now = Instant.parse("2026-01-02T03:04:05Z");
        return new MaintenanceRequestResponse(
                4L,
                7L,
                1L,
                "Leaking sink",
                "Water is leaking under the sink.",
                MaintenanceCategory.PLUMBING,
                MaintenancePriority.HIGH,
                MaintenanceStatus.ASSIGNED,
                now,
                now
        );
    }

    private MaintenanceRequestResponse createResponse(MaintenancePriority priority) {
        Instant now = Instant.parse("2026-01-02T03:04:05Z");
        return new MaintenanceRequestResponse(
                14L,
                7L,
                null,
                "Leaking sink",
                "Water is leaking.",
                MaintenanceCategory.PLUMBING,
                priority,
                MaintenanceStatus.PENDING,
                now,
                now
        );
    }
}
