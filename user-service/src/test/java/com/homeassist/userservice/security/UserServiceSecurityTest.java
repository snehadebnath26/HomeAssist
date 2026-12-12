package com.homeassist.userservice.security;

import com.homeassist.userservice.dto.UserResponse;
import com.homeassist.userservice.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(com.homeassist.userservice.controller.UserController.class)
@Import({SecurityConfiguration.class, JwtPublicKeyLoader.class})
class UserServiceSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @DynamicPropertySource
    static void configureSecurity(DynamicPropertyRegistry registry) {
        JwtTestSupport.registerProperties(registry);
    }

    @Test
    void missingAndInvalidBearerTokensAreUnauthorized() throws Exception {
        mockMvc.perform(get("/api/users/17"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/17").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void residentCanReadAndUpdateOnlyOwnProfile() throws Exception {
        when(userService.getById(17L)).thenReturn(user(17L));
        when(userService.update(org.mockito.ArgumentMatchers.eq(17L),
                org.mockito.ArgumentMatchers.any())).thenReturn(user(17L));
        String token = JwtTestSupport.token("RESIDENT", 17L);

        mockMvc.perform(get("/api/users/17").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(17));
        mockMvc.perform(put("/api/users/17")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(17));
        verify(userService).update(org.mockito.ArgumentMatchers.eq(17L),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void residentCannotReadOrUpdateAnotherProfile() throws Exception {
        String token = JwtTestSupport.token("RESIDENT", 17L);

        mockMvc.perform(get("/api/users/99").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/users/99")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userRequest()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanReadAllResidentProfiles() throws Exception {
        when(userService.getAll()).thenReturn(List.of(user(17L), user(99L)));

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + JwtTestSupport.token("ADMIN", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void registrationIsNotPublicButAuthServiceCredentialCanProvisionProfiles() throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userRequest()))
                .andExpect(status().isUnauthorized());

        when(userService.register(org.mockito.ArgumentMatchers.any())).thenReturn(user(17L));
        mockMvc.perform(post("/api/users/register")
                        .header("X-HomeAssist-Internal-Service-Token", "test-auth-service-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userRequest()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(17));
    }

    @Test
    void identityHeadersDoNotAuthenticateARequest() throws Exception {
        mockMvc.perform(get("/api/users/17")
                        .header("X-User-Id", "17")
                        .header("X-Role", "RESIDENT"))
                .andExpect(status().isUnauthorized());
    }

    private UserResponse user(Long id) {
        return new UserResponse(
                id,
                "Resident",
                "resident@example.com",
                "555-0101",
                "1 Main Street",
                null,
                "Springfield",
                "CA",
                "90210"
        );
    }

    private String userRequest() {
        return """
                {
                  "name": "Resident",
                  "email": "resident@example.com",
                  "password": "password",
                  "phone": "555-0101",
                  "addressLine1": "1 Main Street",
                  "addressLine2": null,
                  "city": "Springfield",
                  "state": "CA",
                  "postalCode": "90210"
                }
                """;
    }
}
