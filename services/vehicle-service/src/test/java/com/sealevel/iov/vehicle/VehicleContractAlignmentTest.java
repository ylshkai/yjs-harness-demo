package com.sealevel.iov.vehicle;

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

/**
 * Structural alignment: every operation in the committed contract must exist in the
 * generated OpenAPI document, with the same operationId and status codes.
 * This is deliberately a subset check, not a full schema diff.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VehicleContractAlignmentTest {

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

                assertRequestHeaders(contract, contractOp, generatedOp, method + " " + path);
            }
        }
    }

    @Test
    void vehicleSchemaFieldsMatchContract() throws Exception {
        Map<String, Object> contract = loadContract();
        Map<String, Object> generated = generatedSpec();
        Map<String, Object> expectedSchema = map(map(map(contract.get("components")).get("schemas")).get("Vehicle"));
        Map<String, Object> candidate = map(map(generated.get("components")).get("schemas")).values().stream()
                .map(this::map)
                .filter(schema -> map(schema.getOrDefault("properties", Map.of()))
                        .keySet().containsAll(List.of("vin", "terminalCode", "terminalBindStatus")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("generated Vehicle schema not found"));
        assertThat(map(candidate.get("properties")).keySet())
                .containsExactlyInAnyOrderElementsOf(map(expectedSchema.get("properties")).keySet());
    }

    @Test
    void bindRequestFieldsMatchContract() throws Exception {
        Map<String, Object> contract = loadContract();
        Map<String, Object> generated = generatedSpec();
        Map<String, Object> expectedSchema = map(map(map(contract.get("components")).get("schemas"))
                .get("BindTerminalRequest"));
        Map<String, Object> candidate = map(map(generated.get("components")).get("schemas")).values().stream()
                .map(this::map)
                .filter(schema -> map(schema.getOrDefault("properties", Map.of()))
                        .keySet().equals(java.util.Set.of("terminalCode")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("generated BindTerminalRequest schema not found"));
        assertThat(map(candidate.get("properties")).keySet())
                .containsExactlyInAnyOrderElementsOf(map(expectedSchema.get("properties")).keySet());
    }

    private Map<String, Object> generatedSpec() throws Exception {
        String body = rest.getForObject("http://localhost:" + port + "/v3/api-docs", String.class);
        return objectMapper.readValue(body, new TypeReference<>() {
        });
    }

    private void assertRequestHeaders(Map<String, Object> contract,
                                      Map<String, Object> contractOp,
                                      Map<String, Object> generatedOp,
                                      String where) {
        Object params = contractOp.get("parameters");
        if (!(params instanceof List<?> list)) {
            return;
        }
        List<Map<String, Object>> generatedParams = mapList(generatedOp.get("parameters"));
        for (Object raw : list) {
            Map<String, Object> param = resolveParameter(contract, map(raw));
            if (!"header".equals(param.get("in"))) {
                continue;
            }
            String name = String.valueOf(param.get("name"));
            assertThat(generatedParams)
                    .as("header " + name + " for " + where)
                    .anySatisfy(generated -> {
                        assertThat(generated.get("name")).isEqualTo(name);
                        assertThat(generated.get("in")).isEqualTo("header");
                        assertThat(generated.get("required")).isEqualTo(param.get("required"));
                    });
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> resolveParameter(Map<String, Object> contract, Map<String, Object> param) {
        Object ref = param.get("$ref");
        if (ref == null) {
            return param;
        }
        String name = ref.toString().substring(ref.toString().lastIndexOf('/') + 1);
        Map<String, Object> parameters = map(map(contract.get("components")).get("parameters"));
        return map(parameters.get(name));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadContract() throws Exception {
        Path path = Path.of("contracts", "openapi", "vehicle.v1.yaml");
        if (!Files.exists(path)) {
            path = Path.of("..", "..", "contracts", "openapi", "vehicle.v1.yaml");
        }
        try (InputStream input = Files.newInputStream(path)) {
            return new Yaml().load(input);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> mapList(Object value) {
        return value == null ? List.of() : (List<Map<String, Object>>) value;
    }
}
