package com.trusttrace.backend;

import com.trusttrace.backend.config.TrustTraceProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(TrustTraceProperties.class)
public class TrustTraceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrustTraceApplication.class, args);
    }
}
