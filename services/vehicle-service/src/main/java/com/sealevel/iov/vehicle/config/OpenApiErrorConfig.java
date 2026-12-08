package com.sealevel.iov.vehicle.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;

/**
 * Adds the standard error responses to every operation without replacing the
 * inferred 200 response. This keeps the generated spec aligned with the
 * committed contract and gives the generated TypeScript client the error codes.
 */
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
                if (operation.getRequestBody() != null || path.endsWith("/terminal")) {
                    add(operation, "409", "State or idempotency conflict");
                }
                if (path.startsWith("/api/v1/vehicles/") && path.endsWith("/terminal")) {
                    add(operation, "503", "Terminal service unavailable");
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
