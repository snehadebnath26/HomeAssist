package com.homeassist.apigateway;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.netty.DisposableServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewaySecurityIntegrationTest {
    private static final DisposableServer ECHO_SERVER = GatewayTestSupport.startEchoServer();
    private static final String ECHO_URI = "http://127.0.0.1:" + ECHO_SERVER.port();

    @Autowired
    private WebTestClient webTestClient;

    @DynamicPropertySource
    static void configureGatewayProperties(DynamicPropertyRegistry registry) {
        GatewayTestSupport.registerJwtProperties(registry);
        registry.add("homeassist.routes.auth-service-uri", () -> ECHO_URI);
        registry.add("homeassist.routes.user-service-uri", () -> ECHO_URI);
        registry.add("homeassist.routes.maintenance-service-uri", () -> ECHO_URI);
        registry.add("homeassist.routes.technician-service-uri", () -> ECHO_URI);
    }

    @AfterAll
    static void stopEchoServer() {
        ECHO_SERVER.disposeNow();
    }

    @Test
    void registrationAndLoginRoutesArePublic() {
        webTestClient.post()
                .uri("/api/auth/register")
                .bodyValue("{}")
                .exchange()
                .expectStatus().isOk();

        webTestClient.post()
                .uri("/api/auth/login")
                .bodyValue("{}")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void protectedRouteRejectsMissingToken() {
        webTestClient.get()
                .uri("/api/users/123")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void protectedRouteRejectsInvalidToken() {
        webTestClient.get()
                .uri("/api/users/123")
                .headers(headers -> headers.setBearerAuth("not-a-jwt"))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void protectedRouteRejectsExpiredToken() {
        webTestClient.get()
                .uri("/api/users/123")
                .headers(headers -> headers.setBearerAuth(
                        GatewayTestSupport.expiredToken("RESIDENT", "RESIDENT", 123L)
                ))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void protectedRouteRejectsTokenSignedByAnotherKeyOrWrongIssuer() {
        webTestClient.get()
                .uri("/api/users/123")
                .headers(headers -> headers.setBearerAuth(
                        GatewayTestSupport.tokenSignedByUntrustedKey("RESIDENT", "RESIDENT", 123L)
                ))
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get()
                .uri("/api/users/123")
                .headers(headers -> headers.setBearerAuth(
                        GatewayTestSupport.wrongIssuerToken("RESIDENT", "RESIDENT", 123L)
                ))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void residentCanReadOwnProfileAndOwnMaintenanceList() {
        String token = GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L);

        webTestClient.get()
                .uri("/api/users/123")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        webTestClient.get()
                .uri("/api/maintenance/user/123")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void residentCanUpdateOnlyTheirOwnProfile() {
        String token = GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L);

        webTestClient.put()
                .uri("/api/users/123")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        webTestClient.put()
                .uri("/api/users/999")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void residentCanSearchTechniciansButCannotModifyTechnicianProfiles() {
        String token = GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L);

        webTestClient.get()
                .uri("/api/technicians/available")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        webTestClient.put()
                .uri("/api/technicians/456/availability")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void technicianCanAccessOwnJobRoutesAndLifecycleOperations() {
        String token = GatewayTestSupport.token("TECHNICIAN", "TECHNICIAN", 456L);

        webTestClient.get()
                .uri("/api/maintenance")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        webTestClient.get()
                .uri("/api/technicians/456/jobs/123")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        webTestClient.put()
                .uri("/api/maintenance/123/accept")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void residentCannotAccessTechnicianAssignedJobList() {
        String token = GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L);

        webTestClient.get()
                .uri("/api/maintenance")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void technicianMaintenanceListForwardsValidatedIdentityAndBearerToken() {
        String token = GatewayTestSupport.token("TECHNICIAN", "TECHNICIAN", 456L);

        webTestClient.get()
                .uri("/api/maintenance")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Echo-Principal-Id", "456")
                .expectHeader().valueEquals("X-Echo-Role", "TECHNICIAN")
                .expectHeader().valueEquals("X-Echo-Principal-Type", "TECHNICIAN")
                .expectHeader().valueEquals("X-Echo-Authorization", "Bearer " + token);
    }

    @Test
    void adminCanAccessApplicationApis() {
        String token = GatewayTestSupport.token("ADMIN", "ADMIN", null);

        webTestClient.delete()
                .uri("/api/users/123")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        webTestClient.get()
                .uri("/api/maintenance")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void insufficientRoleIsForbidden() {
        String residentToken = GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L);
        String technicianToken = GatewayTestSupport.token("TECHNICIAN", "TECHNICIAN", 456L);

        webTestClient.put()
                .uri("/api/technicians/456/availability")
                .headers(headers -> headers.setBearerAuth(residentToken))
                .exchange()
                .expectStatus().isForbidden();

        webTestClient.get()
                .uri("/api/users")
                .headers(headers -> headers.setBearerAuth(technicianToken))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void gatewayOverwritesSpoofedIdentityHeadersAndRemovesBearerToken() {
        String token = GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L);

        webTestClient.get()
                .uri("/api/users/123")
                .headers(headers -> {
                    headers.setBearerAuth(token);
                    headers.set("X-HomeAssist-Authenticated-Subject", "attacker");
                    headers.set("X-HomeAssist-Principal-Id", "999");
                    headers.set("X-HomeAssist-Role", "ADMIN");
                    headers.set("X-HomeAssist-Principal-Type", "ADMIN");
                    headers.set("X-Authenticated-User", "attacker");
                    headers.set(
                            "X-HomeAssist-Internal-Service-Token",
                            "forged-service-credential"
                    );
                })
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Echo-Trusted-Subject", "9001")
                .expectHeader().valueEquals("X-Echo-Principal-Id", "123")
                .expectHeader().valueEquals("X-Echo-Role", "RESIDENT")
                .expectHeader().valueEquals("X-Echo-Principal-Type", "RESIDENT")
                .expectHeader().valueEquals("X-Echo-Authorization", "Bearer " + token)
                .expectHeader().valueEquals("X-Echo-Spoofable-User", "absent")
                .expectHeader().valueEquals("X-Echo-Internal-Service-Token", "absent");
    }

    @Test
    void residentCannotReadAnotherResidentsProfileOrAnUnscopedMaintenanceRequest() {
        String token = GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L);

        webTestClient.get()
                .uri("/api/users/999")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isForbidden();

        webTestClient.get()
                .uri("/api/maintenance/999")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isForbidden();
    }
}
