package com.prateek.flashsale.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DownstreamConsumerService {

    @Autowired
    private SseService sseService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // Idempotency caches (one per simulated microservice)
    private final Map<String, Boolean> notificationProcessed = new ConcurrentHashMap<>();
    private final Map<String, Boolean> auditProcessed = new ConcurrentHashMap<>();

    @KafkaListener(topics = "orders_verified", groupId = "notification-service")
    public void notificationListener(String message) {
        try {
            JsonNode payload = objectMapper.readTree(message);
            String eventId = payload.has("eventId") ? payload.get("eventId").asText() : message;

            sseService.broadcastLog("📧 [Notification Service] Received event on 'orders_verified'. Checking idempotency for eventId: " + eventId);

            // Idempotency check
            if (notificationProcessed.putIfAbsent(eventId, Boolean.TRUE) != null) {
                System.out.println("⏭️ [NOTIFICATION] Duplicate detected, skipping eventId: " + eventId);
                sseService.broadcastLog("⏭️ [Notification Service] Duplicate event detected. Skipping eventId: " + eventId);
                return;
            }

            String userId = payload.has("userId") ? payload.get("userId").asText() : "unknown";
            String orderId = payload.has("orderId") ? payload.get("orderId").asText() : "unknown";

            System.out.println("📧 [NOTIFICATION] Email sent to user " + userId + " for order " + orderId);
            sseService.broadcastLog(String.format("📧 [Notification Service] Email sent successfully to User %s for Order %s", userId, orderId));
        } catch (Exception e) {
            System.err.println("❌ [NOTIFICATION] Error processing message: " + e.getMessage());
            sseService.broadcastLog("❌ [Notification Service] Error processing message: " + e.getMessage());
        }
    }

    @KafkaListener(topics = "orders_verified", groupId = "audit-service")
    public void auditListener(String message) {
        try {
            JsonNode payload = objectMapper.readTree(message);
            String eventId = payload.has("eventId") ? payload.get("eventId").asText() : message;

            sseService.broadcastLog("📝 [Audit Service] Received event on 'orders_verified'. Checking idempotency for eventId: " + eventId);

            // Idempotency check
            if (auditProcessed.putIfAbsent(eventId, Boolean.TRUE) != null) {
                System.out.println("⏭️ [AUDIT] Duplicate detected, skipping eventId: " + eventId);
                sseService.broadcastLog("⏭️ [Audit Service] Duplicate event detected. Skipping eventId: " + eventId);
                return;
            }

            String orderId = payload.has("orderId") ? payload.get("orderId").asText() : "unknown";
            String amount = payload.has("amount") ? payload.get("amount").asText() : "0.00";

            System.out.println("📝 [AUDIT] Transaction recorded for order " + orderId + " — amount: $" + amount);
            sseService.broadcastLog(String.format("📝 [Audit Service] Transaction recorded. Order %s — Amount: $%s", orderId, amount));
        } catch (Exception e) {
            System.err.println("❌ [AUDIT] Error processing message: " + e.getMessage());
            sseService.broadcastLog("❌ [Audit Service] Error processing message: " + e.getMessage());
        }
    }
}
