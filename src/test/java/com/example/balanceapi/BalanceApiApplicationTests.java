package com.example.balanceapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "socket.responseTime=3000"   // short time for tests (3 seconds)
})
@AutoConfigureMockMvc
class BalanceApiApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    // ── Test 1: Health endpoint ──────────────────────────────────────────
    @Test
    void healthEndpointReturnsUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.socketResponseTimeMs").value(3000))
                .andExpect(jsonPath("$.totalPackets").exists())
                .andExpect(jsonPath("$.delayPerPacketMs").exists());
    }

    // ── Test 2: Streaming returns NDJSON with correct packet types ───────
    @Test
    void getBalanceStreamsCorrectPackets() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/getBalance")
                .accept(MediaType.APPLICATION_NDJSON))
                .andExpect(status().isOk())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        System.out.println("Streaming response:\n" + body);

        assertTrue(body.contains("\"type\":\"meta\""),  "Should contain meta packet");
        assertTrue(body.contains("\"type\":\"done\""),  "Should contain done packet");
        assertTrue(body.contains("\"_field\""),         "Should contain generic data packets");
        assertTrue(body.contains("\"packet\""),         "Each line should have packet number");
    }

    // ── Test 3: Streaming takes exactly socket.responseTime ms ───────────
    @Test
    void getBalanceTakesExactlyResponseTime() throws Exception {
        long start = System.currentTimeMillis();

        mockMvc.perform(get("/api/getBalance")
                .accept(MediaType.APPLICATION_NDJSON))
                .andExpect(status().isOk())
                .andReturn();

        long elapsed = System.currentTimeMillis() - start;
        System.out.println("Streaming elapsed: " + elapsed + "ms (expected ~3000ms)");

        // Allow 500ms tolerance
        assertTrue(elapsed >= 2500, "Should take at least 2500ms, took: " + elapsed + "ms");
        assertTrue(elapsed <= 4000, "Should not exceed 4000ms, took: " + elapsed + "ms");
    }

    // ── Test 4: Timeout endpoint blocks full responseTime ────────────────
    @Test
    void getBalanceTimeoutBlocksFullResponseTime() throws Exception {
        long start = System.currentTimeMillis();

        mockMvc.perform(get("/api/getBalanceTimeout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.delayMs").value(3000))
                .andExpect(jsonPath("$.data").exists());

        long elapsed = System.currentTimeMillis() - start;
        System.out.println("Timeout elapsed: " + elapsed + "ms (expected ~3000ms)");

        assertTrue(elapsed >= 2500, "Should block at least 2500ms, took: " + elapsed + "ms");
    }

    // ── Test 5: Generic — works if JSON fields change ────────────────────
    @Test
    void getBalanceWorksWithAnyJsonStructure() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/getBalance")
                .accept(MediaType.APPLICATION_NDJSON))
                .andExpect(status().isOk())
                .andReturn();

        String[] lines = result.getResponse().getContentAsString().split("\n");
        System.out.println("Total packets received: " + lines.length);

        // Every line must be valid JSON
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                assertDoesNotThrow(() ->
                    new com.fasterxml.jackson.databind.ObjectMapper().readTree(line),
                    "Each line must be valid JSON: " + line
                );
            }
        }
    }
}
