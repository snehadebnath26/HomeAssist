package com.homeassist.technicianservice.controller;

import com.homeassist.technicianservice.dto.AvailabilityUpdateRequest;
import com.homeassist.technicianservice.dto.SkillsUpdateRequest;
import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.dto.TechnicianRequest;
import com.homeassist.technicianservice.dto.TechnicianResponse;
import com.homeassist.technicianservice.entity.TechnicianSkill;
import com.homeassist.technicianservice.service.TechnicianJobAssignmentService;
import com.homeassist.technicianservice.service.TechnicianJobLifecycleService;
import com.homeassist.technicianservice.service.TechnicianService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/technicians")
@RequiredArgsConstructor
public class TechnicianController {
    private final TechnicianService technicianService;
    private final TechnicianJobAssignmentService technicianJobAssignmentService;
    private final TechnicianJobLifecycleService technicianJobLifecycleService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TechnicianResponse register(@Valid @RequestBody TechnicianRequest request) {
        return technicianService.register(request);
    }

    @GetMapping
    public List<TechnicianResponse> getAll() {
        return technicianService.getAll();
    }

    @GetMapping("/available")
    public List<TechnicianResponse> getAvailable() {
        return technicianService.getAvailable();
    }

    @GetMapping("/skill/{skill}")
    public List<TechnicianResponse> findBySkill(
            @PathVariable TechnicianSkill skill,
            @RequestParam(defaultValue = "false") boolean available,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return technicianService.findBySkill(skill, isResident(jwt) || available);
    }

    @GetMapping("/{id}")
    public TechnicianResponse getById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        if (hasAuthority(authentication, "ROLE_AUTH_SERVICE")) {
            return technicianService.getById(id);
        }
        requireOwnTechnicianOrAdmin(id, jwt);
        return technicianService.getById(id);
    }

    @PutMapping("/{id}")
    public TechnicianResponse update(
            @PathVariable Long id,
            @Valid @RequestBody TechnicianRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireOwnTechnicianOrAdmin(id, jwt);
        return technicianService.update(id, request);
    }

    @PutMapping("/{id}/skills")
    public TechnicianResponse updateSkills(
            @PathVariable Long id,
            @Valid @RequestBody SkillsUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireOwnTechnicianOrAdmin(id, jwt);
        return technicianService.updateSkills(id, request.getSkills());
    }

    @PutMapping("/{id}/availability")
    public TechnicianResponse updateAvailability(
            @PathVariable Long id,
            @Valid @RequestBody AvailabilityUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireOwnTechnicianOrAdmin(id, jwt);
        return technicianService.updateAvailability(id, request.getAvailable());
    }

    @PutMapping("/{technicianId}/jobs/{maintenanceRequestId}")
    public TechnicianJobResponse assignJob(
            @PathVariable Long technicianId,
            @PathVariable Long maintenanceRequestId
    ) {
        return technicianJobAssignmentService.assign(technicianId, maintenanceRequestId);
    }

    @GetMapping("/{technicianId}/jobs/{maintenanceRequestId}")
    public TechnicianJobResponse getJob(
            @PathVariable Long technicianId,
            @PathVariable Long maintenanceRequestId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (!isAdmin(jwt)) {
            requireOwnTechnicianOrAdmin(technicianId, jwt);
            return technicianJobAssignmentService.getJobForTechnician(technicianId, maintenanceRequestId);
        }
        return technicianJobAssignmentService.getJob(technicianId, maintenanceRequestId);
    }

    @PutMapping("/{technicianId}/jobs/{maintenanceRequestId}/accept")
    public TechnicianJobResponse acceptJob(
            @PathVariable Long technicianId,
            @PathVariable Long maintenanceRequestId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireAssignedJobAccess(technicianId, maintenanceRequestId, jwt);
        return technicianJobLifecycleService.accept(technicianId, maintenanceRequestId);
    }

    @PutMapping("/{technicianId}/jobs/{maintenanceRequestId}/start")
    public TechnicianJobResponse startJob(
            @PathVariable Long technicianId,
            @PathVariable Long maintenanceRequestId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireAssignedJobAccess(technicianId, maintenanceRequestId, jwt);
        return technicianJobLifecycleService.start(technicianId, maintenanceRequestId);
    }

    @PutMapping("/{technicianId}/jobs/{maintenanceRequestId}/complete")
    public TechnicianJobResponse completeJob(
            @PathVariable Long technicianId,
            @PathVariable Long maintenanceRequestId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireAssignedJobAccess(technicianId, maintenanceRequestId, jwt);
        return technicianJobLifecycleService.complete(technicianId, maintenanceRequestId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        technicianService.delete(id);
    }

    private void requireOwnTechnicianOrAdmin(Long technicianId, Jwt jwt) {
        if (isAdmin(jwt)) {
            return;
        }
        if (jwt == null
                || !"TECHNICIAN".equals(jwt.getClaimAsString("role"))
                || !technicianId.equals(principalId(jwt))) {
            throw new AccessDeniedException("Access to this technician resource is denied.");
        }
    }

    private void requireAssignedJobAccess(Long technicianId, Long maintenanceRequestId, Jwt jwt) {
        if (isAdmin(jwt)) {
            return;
        }
        requireOwnTechnicianOrAdmin(technicianId, jwt);
        technicianJobAssignmentService.getJobForTechnician(technicianId, maintenanceRequestId);
    }

    private boolean isAdmin(Jwt jwt) {
        return jwt != null && "ADMIN".equals(jwt.getClaimAsString("role"));
    }

    private boolean isResident(Jwt jwt) {
        return jwt != null && "RESIDENT".equals(jwt.getClaimAsString("role"));
    }

    private Long principalId(Jwt jwt) {
        return ((Number) jwt.getClaims().get("principalId")).longValue();
    }

    private boolean hasAuthority(Authentication authentication, String authority) {
        return authentication != null
                && authentication.getAuthorities().stream()
                .anyMatch(grantedAuthority -> authority.equals(grantedAuthority.getAuthority()));
    }
}
