package com.sealevel.iov.terminal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TerminalContractAlignmentTest {

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate rest;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void generatedSpecContainsEveryContractOperation() throws Exception {
        Map<String, Object> contract = loadContract();
        String body = rest.getForObject("http://localhost:" + port + "/v3/api-docs", String.class);
        Map<String, Object> generated = objectMapper.readValue(body, new TypeReference<>() {
        });

        Map<String, Object> contractPaths = map(contract.get("paths"));
        Map<String, Object> generatedPaths = map(generated.get("paths"));

        for (Map.Entry<String, Object> pathEntry : contractPaths.entrySet()) {
            String path = pathEntry.getKey();
            assertThat(generatedPaths).as("path " + path).containsKey(path);
            Map<String, Object> contractOps = map(pathEntry.getValue());
            Map<String, Object> generatedOps = map(generatedPaths.get(path));
            for (Map.Entry<String, Object> opEntry : contractOps.entrySet()) {
                String method = opEntry.getKey();
                assertThat(generatedOps).as(method + " " + path).containsKey(method);
                Map<String, Object> contractOp = map(opEntry.getValue());
                Map<String, Object> generatedOp = map(generatedOps.get(method));
                assertThat(generatedOp.get("operationId"))
                        .as("operationId " + method + " " + path)
                        .isEqualTo(contractOp.get("operationId"));

                Map<String, Object> contractResponses = map(contractOp.get("responses"));
                Map<String, Object> generatedResponses = map(generatedOp.get("responses"));
                for (String status : contractResponses.keySet()) {
                    assertThat(generatedResponses).as("response " + status + " for " + method + " " + path)
                            .containsKey(status);
                }
            }
        }
    }

    @Test
    void terminalSchemaFieldsMatchContract() throws Exception {
        Map<String, Object> contract = loadContract();
        Map<String, Object> generated = generatedSpec();
        Map<String, Object> expectedSchema = map(map(map(contract.get("components")).get("schemas")).get("Terminal"));
        Map<String, Object> candidate = map(map(generated.get("components")).get("schemas")).values().stream()
                .map(this::map)
                .filter(schema -> map(schema.getOrDefault("properties", Map.of()))
                        .keySet().containsAll(List.of("code", "bindVehicleStatus", "vehicleVin")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("generated Terminal schema not found"));
        assertThat(map(candidate.get("properties")).keySet())
                .containsExactlyInAnyOrderElementsOf(map(expectedSchema.get("properties")).keySet());
    }

    @Test
    void operationRequestFieldsMatchContract() throws Exception {
        Map<String, Object> contract = loadContract();
        Map<String, Object> generated = generatedSpec();
        Map<String, Object> expectedSchema = map(map(map(contract.get("components")).get("schemas"))
                .get("TerminalOperationRequest"));
        Map<String, Object> candidate = map(map(generated.get("components")).get("schemas")).values().stream()
                .map(this::map)
                .filter(schema -> map(schema.getOrDefault("properties", Map.of()))
                        .keySet().containsAll(List.of("requestId", "vin")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("generated TerminalOperationRequest schema not found"));
        assertThat(map(candidate.get("properties")).keySet())
                .containsExactlyInAnyOrderElementsOf(map(expectedSchema.get("properties")).keySet());
    }

    private Map<String, Object> generatedSpec() throws Exception {
        String body = rest.getForObject("http://localhost:" + port + "/v3/api-docs", String.class);
        return objectMapper.readValue(body, new TypeReference<>() {
        });
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadContract() throws Exception {
        Path path = Path.of("contracts", "openapi", "terminal.v1.yaml");
        if (!Files.exists(path)) {
            path = Path.of("..", "..", "contracts", "openapi", "terminal.v1.yaml");
        }
        try (InputStream input = Files.newInputStream(path)) {
            return new Yaml().load(input);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }
}
