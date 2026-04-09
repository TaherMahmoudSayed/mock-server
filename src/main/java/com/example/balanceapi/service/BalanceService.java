package com.example.balanceapi.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
public class BalanceService {

    @Value("${socket.responseTime}")
    private long responseTime;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Reads balance.json as a raw JsonNode.
     * Completely generic — works with ANY JSON structure.
     */
    public JsonNode getBalanceData() throws IOException {
        ClassPathResource resource = new ClassPathResource("balance.json");
        try (InputStream is = resource.getInputStream()) {
            return objectMapper.readTree(is);
        }
    }

    /**
     * Flattens ANY JsonNode into a list of packets generically:
     * - Scalar fields (string/number/boolean) -> 1 packet
     * - Nested objects -> 1 packet
     * - Arrays -> 1 packet per element
     *
     * Works regardless of what fields are in balance.json.
     */
    public List<JsonNode> buildPackets(JsonNode root) {
        List<JsonNode> packets = new ArrayList<>();

        root.fields().forEachRemaining(entry -> {
            String fieldName = entry.getKey();
            JsonNode value = entry.getValue();

            if (value.isArray()) {
                for (JsonNode element : value) {
                    ObjectNode packet = objectMapper.createObjectNode();
                    packet.put("_field", fieldName);
                    if (element.isObject()) {
                        element.fields().forEachRemaining(f ->
                                packet.set(f.getKey(), f.getValue()));
                    } else {
                        packet.set("value", element);
                    }
                    packets.add(packet);
                }
            } else if (value.isObject()) {
                ObjectNode packet = objectMapper.createObjectNode();
                packet.put("_field", fieldName);
                value.fields().forEachRemaining(f ->
                        packet.set(f.getKey(), f.getValue()));
                packets.add(packet);
            } else {
                ObjectNode packet = objectMapper.createObjectNode();
                packet.put("_field", fieldName);
                packet.set("value", value);
                packets.add(packet);
            }
        });

        return packets;
    }

    /**
     * KEY FIX: delay between packets so TOTAL streaming time = socket.responseTime exactly.
     *
     * Formula: delayPerPacket = responseTime / totalPackets
     *
     * Example: responseTime=10000ms, 10 packets -> 1000ms per packet
     * Example: responseTime=10000ms, 20 packets -> 500ms per packet
     */
    public long calculateDelayPerPacket(int totalPackets) {
        if (totalPackets <= 0) return responseTime;
        return responseTime / totalPackets;
    }

    public long getResponseTime() {
        return responseTime;
    }
}
