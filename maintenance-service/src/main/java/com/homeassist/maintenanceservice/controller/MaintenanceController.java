package com.homeassist.maintenanceservice.controller;

import com.homeassist.maintenanceservice.dto.CreateMaintenanceRequest;
import com.homeassist.maintenanceservice.dto.MaintenanceRequestResponse;
import com.homeassist.maintenanceservice.dto.UpdateMaintenanceStatusRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import com.homeassist.maintenanceservice.service.MaintenanceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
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

@Validated
@RestController
@RequestMapping("/api/maintenance")
@RequiredArgsConstructor
public class MaintenanceController {
    private final MaintenanceService maintenanceService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MaintenanceRequestResponse create(
            @Valid @RequestBody CreateMaintenanceRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (isResident(jwt) && !request.getUserId().equals(principalId(jwt))) {
            throw new AccessDeniedException("Residents may create requests only for themselves.");
        }
        requireRole(jwt, "RESIDENT", "ADMIN");
        return maintenanceService.create(request);
    }

    @GetMapping
    public List<MaintenanceRequestResponse> getAll(@AuthenticationPrincipal Jwt jwt) {
        if (isAdmin(jwt)) {
            return maintenanceService.getAll();
        }
        if (isTechnician(jwt)) {
            return filterForCaller(maintenanceService.getByTechnicianId(principalId(jwt)), jwt);
        }
        throw forbidden();
    }

    @GetMapping("/{id}")
    public MaintenanceRequestResponse getById(
            @PathVariable @Positive Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        MaintenanceRequestResponse request = maintenanceService.getById(id);
        requireRequestAccess(request, jwt);
        return request;
    }

    @GetMapping("/user/{userId}")
    public List<MaintenanceRequestResponse> getByUserId(
            @PathVariable @Positive Long userId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (isResident(jwt) && !userId.equals(principalId(jwt))) {
            throw forbidden();
        }
        if (!isAdmin(jwt) && !isResident(jwt) && !isTechnician(jwt)) {
            throw forbidden();
        }
        List<MaintenanceRequestResponse> requests = maintenanceService.getByUserId(userId);
        return filterForCaller(requests, jwt);
    }

    @PutMapping("/{id}/status")
    public MaintenanceRequestResponse updateStatus(
            @PathVariable @Positive Long id,
            @Valid @RequestBody UpdateMaintenanceStatusRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (!isAdmin(jwt)) {
            requireRole(jwt, "TECHNICIAN");
            if (request.getStatus() != MaintenanceStatus.ACCEPTED
                    && request.getStatus() != MaintenanceStatus.IN_PROGRESS
                    && request.getStatus() != MaintenanceStatus.COMPLETED) {
                throw forbidden();
            }
            return maintenanceService.updateStatus(id, request.getStatus(), principalId(jwt));
        }
        return maintenanceService.updateStatus(id, request.getStatus());
    }

    @PutMapping("/{id}/accept")
    public MaintenanceRequestResponse accept(
            @PathVariable @Positive Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (isAdmin(jwt)) {
            return maintenanceService.accept(id);
        }
        requireRole(jwt, "TECHNICIAN");
        return maintenanceService.accept(id, principalId(jwt));
    }

    @PutMapping("/{id}/start")
    public MaintenanceRequestResponse start(
            @PathVariable @Positive Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (isAdmin(jwt)) {
            return maintenanceService.start(id);
        }
        requireRole(jwt, "TECHNICIAN");
        return maintenanceService.start(id, principalId(jwt));
    }

    @PutMapping("/{id}/complete")
    public MaintenanceRequestResponse complete(
            @PathVariable @Positive Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (isAdmin(jwt)) {
            return maintenanceService.complete(id);
        }
        requireRole(jwt, "TECHNICIAN");
        return maintenanceService.complete(id, principalId(jwt));
    }

    @PutMapping("/{id}/reconcile-completion")
    public MaintenanceRequestResponse reconcileCompletion(
            @PathVariable @Positive Long id,
            @RequestParam @Positive Long technicianId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (!isAdmin(jwt)) {
            requireRole(jwt, "TECHNICIAN");
            if (!technicianId.equals(principalId(jwt))) {
                throw forbidden();
            }
        }
        return maintenanceService.reconcileCompletedJob(id, technicianId);
    }

    @PutMapping("/{id}/reconcile-assignment")
    public MaintenanceRequestResponse reconcileAssignment(
            @PathVariable @Positive Long id,
            @RequestParam @Positive Long technicianId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireRole(jwt, "ADMIN");
        return maintenanceService.reconcileAssignedJob(id, technicianId);
    }

    @PutMapping("/{id}/assign/{technicianId}")
    public MaintenanceRequestResponse assignTechnician(
            @PathVariable @Positive Long id,
            @PathVariable @Positive Long technicianId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireRole(jwt, "ADMIN");
        return maintenanceService.assignTechnician(id, technicianId);
    }

    @GetMapping("/status/{status}")
    public List<MaintenanceRequestResponse> getByStatus(
            @PathVariable MaintenanceStatus status,
            @AuthenticationPrincipal Jwt jwt
    ) {
        List<MaintenanceRequestResponse> requests = maintenanceService.getByStatus(status);
        if (isAdmin(jwt)) {
            return requests;
        }
        return filterForCaller(requests, jwt);
    }

    private List<MaintenanceRequestResponse> filterForCaller(
            List<MaintenanceRequestResponse> requests,
            Jwt jwt
    ) {
        if (isResident(jwt)) {
            return requests.stream()
                    .filter(request -> principalId(jwt).equals(request.userId()))
                    .toList();
        }
        if (isTechnician(jwt)) {
            return requests.stream()
                    .filter(request -> principalId(jwt).equals(request.technicianId()))
                    .toList();
        }
        if (isAdmin(jwt)) {
            return requests;
        }
        throw forbidden();
    }

    private void requireRequestAccess(MaintenanceRequestResponse request, Jwt jwt) {
        if (isAdmin(jwt)) {
            return;
        }
        if (isResident(jwt) && principalId(jwt).equals(request.userId())) {
            return;
        }
        if (isTechnician(jwt)
                && request.technicianId() != null
                && principalId(jwt).equals(request.technicianId())) {
            return;
        }
        throw forbidden();
    }

    private void requireRole(Jwt jwt, String... allowedRoles) {
        if (jwt != null && List.of(allowedRoles).contains(jwt.getClaimAsString("role"))) {
            return;
        }
        throw forbidden();
    }

    private boolean isAdmin(Jwt jwt) {
        return jwt != null && "ADMIN".equals(jwt.getClaimAsString("role"));
    }

    private boolean isResident(Jwt jwt) {
        return jwt != null && "RESIDENT".equals(jwt.getClaimAsString("role"));
    }

    private boolean isTechnician(Jwt jwt) {
        return jwt != null && "TECHNICIAN".equals(jwt.getClaimAsString("role"));
    }

    private Long principalId(Jwt jwt) {
        return ((Number) jwt.getClaims().get("principalId")).longValue();
    }

    private AccessDeniedException forbidden() {
        return new AccessDeniedException("Access to this maintenance request is denied.");
    }
}
