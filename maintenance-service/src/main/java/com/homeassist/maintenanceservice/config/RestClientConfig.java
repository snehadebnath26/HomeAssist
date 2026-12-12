package com.homeassist.maintenanceservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RestClientConfig {
    @Bean
    public ClientHttpRequestInterceptor authenticatedBearerTokenInterceptor() {
        return new AuthenticatedBearerTokenInterceptor();
    }

    @Bean
    public RestClient userServiceRestClient(
            RestClient.Builder builder,
            @Value("${user.service.base-url}") String userServiceBaseUrl,
            ClientHttpRequestInterceptor authenticatedBearerTokenInterceptor
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        return builder
                .baseUrl(userServiceBaseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(authenticatedBearerTokenInterceptor)
                .build();
    }

    @Bean
    public RestClient technicianServiceRestClient(
            RestClient.Builder builder,
            @Value("${technician.service.base-url}") String technicianServiceBaseUrl,
            ClientHttpRequestInterceptor authenticatedBearerTokenInterceptor
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        return builder.clone()
                .baseUrl(technicianServiceBaseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(authenticatedBearerTokenInterceptor)
                .build();
    }
}
