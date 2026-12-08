package com.sealevel.iov.vehicle.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class FakeTerminalConfig {

    @Bean
    @Primary
    public FakeTerminalClient fakeTerminalClient() {
        return new FakeTerminalClient();
    }
}
