package com.sealevel.iov.vehicle;

import com.sealevel.iov.vehicle.support.FakeTerminalConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeTerminalConfig.class)
@Sql(statements = {
        "DELETE FROM vehicle WHERE vin IN ('VIN-API-0001', 'VIN-API-0002')"
}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class VehicleCreateApiTest {

    @Autowired
    MockMvc mockMvc;

    private static final String BODY = """
            {"machineCode":"MC-API-0001","model":"轻卡 4.5T","saleStatus":"SOLD","serviceStatus":"NOT_OPEN"}
            """;

    @Test
    void create_newVehicle_returns201() throws Exception {
        mockMvc.perform(put("/api/v1/vehicles/VIN-API-0001")
                        .header("Idempotency-Key", "create-api-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("0"))
                .andExpect(jsonPath("$.data.vin").value("VIN-API-0001"))
                .andExpect(jsonPath("$.data.terminalBindStatus").value("UNBOUND"))
                .andExpect(jsonPath("$.data.terminalCode").doesNotExist());
    }

    @Test
    void create_samePayload_returns200() throws Exception {
        mockMvc.perform(put("/api/v1/vehicles/VIN-API-0001")
                        .header("Idempotency-Key", "create-api-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/v1/vehicles/VIN-API-0001")
                        .header("Idempotency-Key", "create-api-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.vin").value("VIN-API-0001"));
    }

    @Test
    void create_differentPayload_returns409() throws Exception {
        mockMvc.perform(put("/api/v1/vehicles/VIN-API-0001")
                        .header("Idempotency-Key", "create-api-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/v1/vehicles/VIN-API-0001")
                        .header("Idempotency-Key", "create-api-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"machineCode":"MC-API-0001","model":"另一个车型","saleStatus":"SOLD","serviceStatus":"NOT_OPEN"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("V0408"));
    }

    @Test
    void create_invalidBody_returns400() throws Exception {
        mockMvc.perform(put("/api/v1/vehicles/VIN-API-0002")
                        .header("Idempotency-Key", "create-api-4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"machineCode":"","model":"","saleStatus":"SOLD"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("A0400"));
    }

    @Test
    void create_blankIdempotencyKey_returns400() throws Exception {
        mockMvc.perform(put("/api/v1/vehicles/VIN-API-0002")
                        .header("Idempotency-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("A0400"));
    }
}
