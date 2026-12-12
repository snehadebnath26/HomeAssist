package com.homeassist.userservice.controller;

import com.homeassist.userservice.dto.LoginRequest;
import com.homeassist.userservice.dto.UserRequest;
import com.homeassist.userservice.dto.UserResponse;
import com.homeassist.userservice.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody UserRequest request) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }

    @GetMapping("/{id}")
    public UserResponse getById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        requireOwnProfileOrAdmin(id, jwt);
        return userService.getById(id);
    }

    @GetMapping
    public List<UserResponse> getAll(@AuthenticationPrincipal Jwt jwt) {
        if (isAdmin(jwt)) {
            return userService.getAll();
        }
        if (isResident(jwt)) {
            return List.of(userService.getById(principalId(jwt)));
        }
        throw new AccessDeniedException("Access to resident profiles is denied.");
    }

    @PutMapping("/{id}")
    public UserResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UserRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        requireOwnProfileOrAdmin(id, jwt);
        return userService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        if (!isAdmin(jwt)) {
            throw new AccessDeniedException("Only administrators may delete resident profiles.");
        }
        userService.delete(id);
    }

    private void requireOwnProfileOrAdmin(Long id, Jwt jwt) {
        if (isAdmin(jwt)) {
            return;
        }
        if (!isResident(jwt) || !id.equals(principalId(jwt))) {
            throw new AccessDeniedException("Access to this resident profile is denied.");
        }
    }

    private boolean isAdmin(Jwt jwt) {
        return "ADMIN".equals(jwt.getClaimAsString("role"));
    }

    private boolean isResident(Jwt jwt) {
        return "RESIDENT".equals(jwt.getClaimAsString("role"));
    }

    private Long principalId(Jwt jwt) {
        return ((Number) jwt.getClaims().get("principalId")).longValue();
    }
}
