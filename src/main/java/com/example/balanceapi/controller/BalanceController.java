package com.example.balanceapi.controller;

import com.example.balanceapi.service.BalanceService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.PrintWriter;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class BalanceController {

    @Autowired
    private BalanceService balanceService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // ─────────────────────────────────────────────────────────────────────
    // GET /api/getBalance
    //
    // Streams packets to the client over exactly socket.responseTime ms.
    //
    // HOW TIMING WORKS:
    //   1. Read JSON and build packet list (generic — any JSON structure)
    //   2. delayPerPacket = socket.responseTime / totalPackets
    //   3. Sleep delayPerPacket between each packet
    //   => Total time = totalPackets * delayPerPacket = socket.responseTime ✅
    // ─────────────────────────────────────────────────────────────────────
    @GetMapping(value = "/getBalance", produces = MediaType.APPLICATION_NDJSON_VALUE)
    public ResponseEntity<StreamingResponseBody> getBalance() {

        StreamingResponseBody stream = outputStream -> {
            try (PrintWriter writer = new PrintWriter(outputStream, true)) {

                JsonNode root = balanceService.getBalanceData();

                // Build generic packets from ANY json structure
                List<JsonNode> dataPackets = balanceService.buildPackets(root);
                int totalPackets = dataPackets.size() + 2; // +2 for meta and done packets

                // Calculate delay so total time = socket.responseTime exactly
                long delayMs = balanceService.calculateDelayPerPacket(totalPackets);
                long responseTime = balanceService.getResponseTime();

                // ── Packet 1: meta ──────────────────────────────────────
//                ObjectNode meta = objectMapper.createObjectNode();
//                meta.put("packet", 1);
//                meta.put("type", "meta");
//                meta.put("totalPackets", totalPackets);
//                meta.put("delayPerPacketMs", delayMs);
//                meta.put("totalResponseTimeMs", responseTime);
//                meta.put("timestamp", Instant.now().toString());
//                writer.println(objectMapper.writeValueAsString(meta));
//                writer.flush();
//                Thread.sleep(delayMs);

                // ── Data packets: one per field/array-element (generic) ─
                int packetNum = 2;
                for (JsonNode packet : dataPackets) {
                    ObjectNode wrapped = objectMapper.createObjectNode();
                  //  wrapped.put("packet", packetNum++);
                    // Merge all fields from the data packet
                    packet.fields().forEachRemaining(f ->
                            wrapped.set(f.getKey(), f.getValue()));
                    writer.println(objectMapper.writeValueAsString(wrapped));
                    writer.flush();
                    Thread.sleep(delayMs);
                }

//                // ── Final packet: done ──────────────────────────────────
//                ObjectNode done = objectMapper.createObjectNode();
//                done.put("packet", packetNum);
//                done.put("type", "done");
//                done.put("status", "complete");
//                done.put("totalPacketsSent", packetNum);
//                done.put("timestamp", Instant.now().toString());
//                writer.println(objectMapper.writeValueAsString(done));
//                writer.flush();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                ObjectNode error = objectMapper.createObjectNode();
                error.put("type", "error");
                error.put("message", e.getMessage());
                try {
                    outputStream.write(objectMapper.writeValueAsBytes(error));
                } catch (Exception ignored) {}
            }
        };

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_NDJSON)
                .body(stream);
    }

    // ─────────────────────────────────────────────────────────────────────
    // GET /api/getBalanceTimeout
    //
    // Blocks for the FULL socket.responseTime before returning anything.
    // Use this to simulate a SocketTimeoutException on the client:
    //   - Set socket.responseTime = 10000 (10s)
    //   - Set client timeout = 3000 (3s)
    //   - Client throws SocketTimeoutException after 3s
    // ─────────────────────────────────────────────────────────────────────
    @GetMapping("/getBalanceTimeout")
    public ResponseEntity<Map<String, Object>> getBalanceTimeout() {
        long responseTime = balanceService.getResponseTime();

        try {
            // Block the full responseTime — nothing sent to client until after this
            Thread.sleep(responseTime);

            JsonNode data = balanceService.getBalanceData();

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("status", "success");
            response.put("message", "Response returned after " + responseTime + "ms");
            response.put("delayMs", responseTime);
            response.put("timestamp", Instant.now().toString());
            response.put("data", data);

            return ResponseEntity.ok(response);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("status", "error");
            error.put("message", "Request interrupted");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        } catch (Exception e) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("status", "error");
            error.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // GET /api/health
    // ─────────────────────────────────────────────────────────────────────
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() throws Exception {
        List<JsonNode> packets = balanceService.buildPackets(balanceService.getBalanceData());
        int totalPackets = packets.size() + 2;
        long delayPerPacket = balanceService.calculateDelayPerPacket(totalPackets);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "UP");
        response.put("socketResponseTimeMs", balanceService.getResponseTime());
        response.put("totalPackets", totalPackets);
        response.put("delayPerPacketMs", delayPerPacket);
        response.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(response);
    }
}
