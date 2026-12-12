package com.homeassist.maintenanceservice.security;

import com.homeassist.maintenanceservice.dto.MaintenanceRequestResponse;
import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.entity.MaintenancePriority;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import com.homeassist.maintenanceservice.service.MaintenanceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(com.homeassist.maintenanceservice.controller.MaintenanceController.class)
@Import({SecurityConfiguration.class, JwtPublicKeyLoader.class})
class MaintenanceServiceSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MaintenanceService maintenanceService;

    @DynamicPropertySource
    static void configureSecurity(DynamicPropertyRegistry registry) {
        JwtTestSupport.registerProperties(registry);
    }

    @Test
    void missingAndInvalidBearerTokensAreUnauthorized() throws Exception {
        mockMvc.perform(get("/api/maintenance/17"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/maintenance/17").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void residentCanReadOnlyOwnMaintenanceRequests() throws Exception {
        when(maintenanceService.getById(17L)).thenReturn(request(17L, 29L));
        String residentToken = JwtTestSupport.token("RESIDENT", 17L);

        mockMvc.perform(get("/api/maintenance/17")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(17));

        when(maintenanceService.getById(18L)).thenReturn(request(99L, 29L));
        mockMvc.perform(get("/api/maintenance/18")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void technicianCanReadAssignedRequestButNotAnotherTechniciansRequest() throws Exception {
        String technicianToken = JwtTestSupport.token("TECHNICIAN", 29L);
        when(maintenanceService.getById(17L)).thenReturn(request(17L, 29L));
        mockMvc.perform(get("/api/maintenance/17")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isOk());

        when(maintenanceService.getById(18L)).thenReturn(request(17L, 30L));
        mockMvc.perform(get("/api/maintenance/18")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void residentCanCreateOnlyForOwnProfileAndCannotMutateLifecycle() throws Exception {
        String residentToken = JwtTestSupport.token("RESIDENT", 17L);
        when(maintenanceService.create(any())).thenReturn(request(17L, null));

        mockMvc.perform(post("/api/maintenance")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(17)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/maintenance")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest(99)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/maintenance/17/complete")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        verify(maintenanceService, never()).complete(17L);
    }

    @Test
    void technicianLifecycleRequiresMatchingAssignedTechnicianAndAdminCanAccessAll() throws Exception {
        String technicianToken = JwtTestSupport.token("TECHNICIAN", 29L);
        when(maintenanceService.complete(17L, 29L)).thenReturn(request(17L, 29L));

        mockMvc.perform(put("/api/maintenance/17/complete")
                        .header("Authorization", "Bearer " + technicianToken))
                .andExpect(status().isOk());
        verify(maintenanceService).complete(17L, 29L);

        when(maintenanceService.getAll()).thenReturn(List.of(request(17L, 29L), request(99L, 30L)));
        mockMvc.perform(get("/api/maintenance")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("ADMIN", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void assignmentReconciliationIsAdminOnly() throws Exception {
        when(maintenanceService.reconcileAssignedJob(4L, 1L)).thenReturn(request(17L, 1L));

        mockMvc.perform(put("/api/maintenance/4/reconcile-assignment")
                        .param("technicianId", "1")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("ADMIN", null)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/maintenance/4/reconcile-assignment")
                        .param("technicianId", "1")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("RESIDENT", 17L)))
                .andExpect(status().isForbidden());

        verify(maintenanceService).reconcileAssignedJob(4L, 1L);
    }

    @Test
    void technicianCollectionReturnsOnlyAssignedJobsAndResidentCannotUseUnscopedList() throws Exception {
        when(maintenanceService.getByUserId(17L)).thenReturn(
                List.of(request(17L, 29L), request(99L, 30L))
        );
        mockMvc.perform(get("/api/maintenance/user/17")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("RESIDENT", 17L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(17));

        mockMvc.perform(get("/api/maintenance")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("RESIDENT", 17L)))
                .andExpect(status().isForbidden());

        verify(maintenanceService, never()).getAll();

        when(maintenanceService.getByTechnicianId(29L))
                .thenReturn(List.of(request(17L, 29L), request(99L, 30L)));
        mockMvc.perform(get("/api/maintenance")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("TECHNICIAN", 29L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].technicianId").value(29));

        when(maintenanceService.getAll()).thenReturn(List.of(request(17L, 29L), request(99L, 30L)));
        mockMvc.perform(get("/api/maintenance")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("ADMIN", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    private MaintenanceRequestResponse request(Long userId, Long technicianId) {
        Instant now = Instant.parse("2026-01-02T03:04:05Z");
        return new MaintenanceRequestResponse(
                17L,
                userId,
                technicianId,
                "Leaking sink",
                "Water is leaking under the sink.",
                MaintenanceCategory.PLUMBING,
                MaintenancePriority.HIGH,
                MaintenanceStatus.ASSIGNED,
                now,
                now
        );
    }

    private String createRequest(long userId) {
        return """
                {
                  "userId": %d,
                  "title": "Leaking sink",
                  "description": "Water is leaking",
                  "category": "PLUMBING",
                  "priority": "HIGH"
                }
                """.formatted(userId);
    }
}
