package com.homeassist.technicianservice.security;

import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.dto.TechnicianResponse;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.entity.TechnicianSkill;
import com.homeassist.technicianservice.service.TechnicianJobAssignmentService;
import com.homeassist.technicianservice.service.TechnicianJobLifecycleService;
import com.homeassist.technicianservice.service.TechnicianService;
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
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(com.homeassist.technicianservice.controller.TechnicianController.class)
@Import({SecurityConfiguration.class, JwtPublicKeyLoader.class})
class TechnicianServiceSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TechnicianService technicianService;

    @MockBean
    private TechnicianJobAssignmentService technicianJobAssignmentService;

    @MockBean
    private TechnicianJobLifecycleService technicianJobLifecycleService;

    @DynamicPropertySource
    static void configureSecurity(DynamicPropertyRegistry registry) {
        JwtTestSupport.registerProperties(registry);
    }

    @Test
    void missingAndInvalidBearerTokensAreUnauthorized() throws Exception {
        mockMvc.perform(get("/api/technicians/17"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/technicians/17").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/technicians/17")
                        .header("X-User-Id", "17")
                        .header("X-Role", "TECHNICIAN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void technicianCanReadAndUpdateOnlyOwnProfile() throws Exception {
        when(technicianService.getById(17L)).thenReturn(technician(17L));
        when(technicianService.updateAvailability(eq(17L), eq(true))).thenReturn(technician(17L));
        String token = JwtTestSupport.token("TECHNICIAN", 17L);

        mockMvc.perform(get("/api/technicians/17").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(17));
        mockMvc.perform(put("/api/technicians/17/availability")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/technicians/99").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/technicians/99/availability")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":true}"))
                .andExpect(status().isForbidden());
        verify(technicianService, never()).updateAvailability(99L, true);
    }

    @Test
    void residentCanUseOnlyAvailableTechnicianDiscovery() throws Exception {
        when(technicianService.getAvailable()).thenReturn(List.of(technician(17L)));
        when(technicianService.findBySkill(TechnicianSkill.PLUMBING, true))
                .thenReturn(List.of(technician(17L)));
        String token = JwtTestSupport.token("RESIDENT", 900L);

        mockMvc.perform(get("/api/technicians/available")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/technicians/skill/PLUMBING?available=false")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        verify(technicianService).findBySkill(TechnicianSkill.PLUMBING, true);
        mockMvc.perform(get("/api/technicians/17")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void technicianCannotReadAnotherTechniciansJob() throws Exception {
        when(technicianJobAssignmentService.getJobForTechnician(17L, 44L))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("Denied"));
        String token = JwtTestSupport.token("TECHNICIAN", 17L);

        mockMvc.perform(get("/api/technicians/17/jobs/44")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/technicians/99/jobs/44")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        verify(technicianJobAssignmentService, never()).getJobForTechnician(99L, 44L);
    }

    @Test
    void technicianCanPerformLifecycleOnlyOnOwnAssignedJob() throws Exception {
        when(technicianJobAssignmentService.getJobForTechnician(17L, 44L))
                .thenReturn(job(17L, 44L));
        when(technicianJobLifecycleService.accept(17L, 44L)).thenReturn(job(17L, 44L));
        String token = JwtTestSupport.token("TECHNICIAN", 17L);

        mockMvc.perform(put("/api/technicians/17/jobs/44/accept")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/technicians/99/jobs/44/accept")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        verify(technicianJobLifecycleService, never()).accept(99L, 44L);
    }

    @Test
    void adminCanManageProfilesAndMaintenanceServiceCanAssignJobs() throws Exception {
        when(technicianService.getAll()).thenReturn(List.of(technician(17L)));
        mockMvc.perform(get("/api/technicians")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("ADMIN", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        when(technicianJobAssignmentService.assign(17L, 44L)).thenReturn(job(17L, 44L));
        mockMvc.perform(put("/api/technicians/17/jobs/44")
                        .header("X-HomeAssist-Internal-Service-Token", "test-maintenance-service-token"))
                .andExpect(status().isOk());
        verify(technicianJobAssignmentService).assign(17L, 44L);
    }

    @Test
    void authServiceCanVerifyTechnicianProfileWithItsInternalCredential() throws Exception {
        when(technicianService.getById(17L)).thenReturn(technician(17L));

        mockMvc.perform(get("/api/technicians/17")
                        .header("X-HomeAssist-Internal-Service-Token", "test-auth-service-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(17));
    }

    private TechnicianResponse technician(Long id) {
        return new TechnicianResponse(
                id,
                "Technician",
                "tech@example.com",
                "555-0101",
                Set.of(TechnicianSkill.PLUMBING),
                true,
                5,
                "1 Main Street"
        );
    }

    private TechnicianJobResponse job(Long technicianId, Long requestId) {
        Instant now = Instant.parse("2026-01-02T03:04:05Z");
        return new TechnicianJobResponse(
                21L,
                requestId,
                technicianId,
                TechnicianJobStatus.ACCEPTED,
                now,
                now
        );
    }
}
