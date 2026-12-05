package com.trusttrace.backend.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private static final List<String> ALLOWED_METHODS = List.of(
            "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"
    );

    private static final List<String> DEFAULT_ORIGINS = List.of(
            "https://trust-trace-eight.vercel.app",
            "https://*.vercel.app",
            "http://localhost:5173",
            "http://127.0.0.1:5173"
    );

    private final TrustTraceProperties properties;
    private final String frontendCorsUrl;

    public WebMvcConfig(
            TrustTraceProperties properties,
            @Value("${FRONTEND_CORS_URL:}") String frontendCorsUrl
    ) {
        this.properties = properties;
        this.frontendCorsUrl = frontendCorsUrl;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] patterns = resolveAllowedOriginPatterns().toArray(new String[0]);
        registry.addMapping("/**")
                .allowedOriginPatterns(patterns)
                .allowedMethods(ALLOWED_METHODS.toArray(new String[0]))
                .allowedHeaders("*")
                .exposedHeaders("Authorization", "Content-Type")
                .allowCredentials(true)
                .maxAge(3600L);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(resolveAllowedOriginPatterns());
        config.setAllowedMethods(ALLOWED_METHODS);
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilterRegistration(
            CorsConfigurationSource corsConfigurationSource
    ) {
        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(
                new CorsFilter(corsConfigurationSource)
        );
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    public List<String> resolveAllowedOriginPatterns() {
        Set<String> origins = new LinkedHashSet<>();
        addParsedOrigins(origins, frontendCorsUrl);
        if (properties.cors() != null && properties.cors().allowedOrigins() != null) {
            for (String entry : properties.cors().allowedOrigins()) {
                addParsedOrigins(origins, entry);
            }
        }
        origins.addAll(DEFAULT_ORIGINS);
        return new ArrayList<>(origins);
    }

    private void addParsedOrigins(Set<String> target, String rawOrigins) {
        if (rawOrigins == null || rawOrigins.isBlank()) {
            return;
        }
        Arrays.stream(rawOrigins.split(","))
                .map(String::trim)
                .map(origin -> origin.replaceAll("^['\"]+|['\"]+$", ""))
                .map(String::trim)
                .map(origin -> origin.replaceAll("/+$", ""))
                .filter(origin -> !origin.isBlank())
                .forEach(target::add);
    }
}
