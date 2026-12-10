package com.tindahanko.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class HttpClientConfig {

    @Value("${external.api.connect-timeout-ms:5000}")
    private int connectTimeoutMs;

    @Value("${external.api.read-timeout-ms:5000}")
    private int readTimeoutMs;

    @Bean
    public RestTemplate externalApiRestTemplate() {
        return buildTimeoutBoundedRestTemplate(connectTimeoutMs, readTimeoutMs);
    }

    public static RestTemplate buildTimeoutBoundedRestTemplate(int connectMs, int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(Math.max(500, connectMs)));
        factory.setReadTimeout(Duration.ofMillis(Math.max(500, readMs)));
        return new RestTemplate(factory);
    }
}
