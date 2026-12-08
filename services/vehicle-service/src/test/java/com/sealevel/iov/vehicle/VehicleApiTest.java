package com.sealevel.iov.vehicle;

import com.sealevel.iov.vehicle.support.FakeTerminalConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeTerminalConfig.class)
class VehicleApiTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void bindReplayAndUnbindOverHttp() throws Exception {
        String bindKey = "api-bind-" + UUID.randomUUID();
        String unbindKey = "api-unbind-" + UUID.randomUUID();

        mockMvc.perform(put("/api/v1/vehicles/VIN-DEMO-0001/terminal")
                        .header("Idempotency-Key", bindKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminalCode\":\"T-1001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("0"))
                .andExpect(jsonPath("$.data.terminalBindStatus").value("BOUND"))
                .andExpect(jsonPath("$.data.terminalCode").value("T-1001"));

        mockMvc.perform(put("/api/v1/vehicles/VIN-DEMO-0001/terminal")
                        .header("Idempotency-Key", bindKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminalCode\":\"T-1001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.terminalBindStatus").value("BOUND"));

        mockMvc.perform(delete("/api/v1/vehicles/VIN-DEMO-0001/terminal")
                        .header("Idempotency-Key", unbindKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.terminalBindStatus").value("UNBOUND"))
                .andExpect(jsonPath("$.data.terminalCode").doesNotExist());
    }

    @Test
    void missingIdempotencyKeyReturns400() throws Exception {
        mockMvc.perform(put("/api/v1/vehicles/VIN-DEMO-0001/terminal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminalCode\":\"T-1001\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("A0400"));
    }

    @Test
    void invalidServiceStatusReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/vehicles").param("serviceStatus", "BAD"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("A0400"));
    }
}
