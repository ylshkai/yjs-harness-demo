package com.sealevel.iov.vehicle.infra;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class TerminalClientConfig {

    @Bean
    RestClient terminalRestClient(RestClient.Builder builder,
                                  @Value("${terminal.base-url:http://localhost:8081}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(500);
        factory.setReadTimeout(1000);
        return builder.baseUrl(baseUrl).requestFactory(factory).build();
    }
}
