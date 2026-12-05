package com.trusttrace.backend.config;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient mlRestClient(TrustTraceProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(properties.ml().connectTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(properties.ml().readTimeoutMs()));

        String baseUrl = properties.ml().baseUrl();
        String normalizedBaseUrl = (baseUrl != null && !baseUrl.isBlank())
                ? baseUrl.trim().replaceAll("/+$", "")
                : "http://127.0.0.1:8000";

        return RestClient.builder()
                .baseUrl(normalizedBaseUrl)
                .requestFactory(factory)
                .build();
    }
}
