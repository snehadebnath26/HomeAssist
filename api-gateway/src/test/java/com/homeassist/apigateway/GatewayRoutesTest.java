package com.homeassist.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutesTest {
    @Autowired
    private RouteLocator routeLocator;

    @DynamicPropertySource
    static void configureJwtKey(DynamicPropertyRegistry registry) {
        GatewayTestSupport.registerJwtProperties(registry);
    }

    @Test
    void routesServicePrefixesWithoutRewritingPaths() {
        Map<String, Route> routes = routeLocator.getRoutes()
                .collectMap(Route::getId)
                .block();

        assertThat(routes).containsKeys(
                "auth-service",
                "user-service",
                "maintenance-service",
                "technician-service"
        );
        assertRoute(routes.get("auth-service"), "http://localhost:8084", "/api/auth/login");
        assertRoute(routes.get("user-service"), "http://localhost:8081", "/api/users/123");
        assertRoute(routes.get("maintenance-service"), "http://localhost:8082", "/api/maintenance/123");
        assertRoute(routes.get("technician-service"), "http://localhost:8083", "/api/technicians/123");
    }

    private void assertRoute(Route route, String uri, String path) {
        assertThat(route.getUri()).isEqualTo(URI.create(uri));
        assertThat(route.getFilters()).isEmpty();

        ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path).build());
        assertThat(Mono.from(route.getPredicate().apply(exchange)).block()).isTrue();
    }
}
