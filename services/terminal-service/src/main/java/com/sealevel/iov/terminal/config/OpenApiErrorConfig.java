package com.sealevel.iov.terminal.config;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;

@Configuration
public class OpenApiErrorConfig {

    @Bean
    OpenApiCustomizer errorResponsesCustomizer() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
                add(operation, "400", "Invalid request");
                if (path.contains("{")) {
                    add(operation, "404", "Resource not found");
                }
                if (operation.getRequestBody() != null) {
                    add(operation, "409", "State or idempotency conflict");
                }
            }));
        };
    }

    private void add(Operation operation, String code, String description) {
        if (operation.getResponses() == null) {
            operation.setResponses(new ApiResponses());
        }
        operation.getResponses().putIfAbsent(code, new ApiResponse().description(description));
    }
}
