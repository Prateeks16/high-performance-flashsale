package com.prateek.flashsale.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class PurchaseService {

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private SseService sseService;

    public String processPurchase(Long productId, Long userId) {
        String key = "product_stock_" + productId;

        sseService.broadcastLog(String.format("⚡ [Purchase] Purchase request initiated by User %d for Product %d", userId, productId));

        // 1. Redis Check (The Gatekeeper)
        Long stockLeft = redisTemplate.opsForValue().decrement(key);

        if (stockLeft >= 0) {
            // --- REDIS SAYS YES ---
            sseService.broadcastLog(String.format("🟢 [Redis] Stock check passed. Decrement successful. Remaining stock: %d", stockLeft));

            // 2. Send to Kafka (The Fast Lane)
            String message = productId + "," + userId;
            kafkaTemplate.send("flashsale_orders", message);
            sseService.broadcastLog("⚡ [Kafka] Dispatched order request to 'flashsale_orders' topic.");

            return "Request Accepted! Processing in background.";
        } else {
            // --- REDIS SAYS NO ---
            sseService.broadcastLog("🔴 [Redis] Stock check failed. Product is sold out!");
            return "Sold Out!";
        }
    }
}