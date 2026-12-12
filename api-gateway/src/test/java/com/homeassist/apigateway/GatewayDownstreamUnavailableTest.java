package com.homeassist.apigateway;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayDownstreamUnavailableTest {
    private static final String UNAVAILABLE_SERVICE_URI = "http://localhost:" + unusedPort();

    @Autowired
    private WebTestClient webTestClient;

    @DynamicPropertySource
    static void configureUnavailableRoutes(DynamicPropertyRegistry registry) {
        GatewayTestSupport.registerJwtProperties(registry);
        registry.add("homeassist.routes.user-service-uri", () -> UNAVAILABLE_SERVICE_URI);
        registry.add("homeassist.routes.maintenance-service-uri", () -> UNAVAILABLE_SERVICE_URI);
        registry.add("homeassist.routes.technician-service-uri", () -> UNAVAILABLE_SERVICE_URI);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/technicians/1",
            "/api/technicians/2",
            "/api/maintenance",
            "/api/maintenance/4",
            "/api/technicians/1/jobs/4"
    })
    void authorizedVerificationRequestReportsUnavailableDownstream(String path) {
        String adminToken = GatewayTestSupport.token("ADMIN", "ADMIN", null);

        webTestClient.get()
                .uri(path)
                .headers(headers -> headers.setBearerAuth(adminToken))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.message").isEqualTo("Downstream service is unavailable.");
    }

    @org.junit.jupiter.api.Test
    void downstreamFailureDoesNotBypassGatewayAuthenticationOrAuthorization() {
        webTestClient.get()
                .uri("/api/technicians/1")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get()
                .uri("/api/maintenance")
                .headers(headers -> headers.setBearerAuth(
                        GatewayTestSupport.token("RESIDENT", "RESIDENT", 123L)
                ))
                .exchange()
                .expectStatus().isForbidden();
    }

    private static int unusedPort() {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
