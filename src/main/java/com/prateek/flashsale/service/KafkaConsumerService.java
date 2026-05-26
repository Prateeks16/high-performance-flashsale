package com.prateek.flashsale.service;

import com.prateek.flashsale.model.Order;
import com.prateek.flashsale.model.OutboxEvent;
import com.prateek.flashsale.model.Product;
import com.prateek.flashsale.repository.OrderRepository;
import com.prateek.flashsale.repository.OutboxEventRepository;
import com.prateek.flashsale.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class KafkaConsumerService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private SseService sseService;

    @KafkaListener(topics = "flashsale_orders", groupId = "flashsale-group")
    @Transactional
    public void consume(String message) {
        String[] parts = message.split(",");
        Long productId = Long.parseLong(parts[0]);
        Long userId = Long.parseLong(parts[1]);

        System.out.println("Kafka received: " + message);
        sseService.broadcastLog(String.format("📥 [Kafka] Received order request: product=%d, user=%d", productId, userId));

        // Find Price (Simulated or from DB)
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        // ─── STEP 1: Save Order to Database ───
        Order order = new Order();
        order.setProductId(productId);
        order.setUserId(userId);
        order.setAmount(product.getPrice());
        order.setOrderTime(LocalDateTime.now());

        orderRepository.save(order);
        System.out.println("Order Saved to DB: " + order.getId());
        sseService.broadcastLog("💾 [DB] Order record inserted into orders table, ID: " + order.getId());

        // ─── STEP 2: Save Outbox Event (Atomic with Order) ───
        String outboxPayload = String.format(
                "{\"orderId\":%d,\"userId\":%d,\"productId\":%d,\"amount\":%.2f,\"orderTime\":\"%s\",\"eventId\":\"%s\"}",
                order.getId(), userId, productId, product.getPrice(), order.getOrderTime(),
                java.util.UUID.randomUUID().toString()
        );

        OutboxEvent outboxEvent = new OutboxEvent(
                "Order",
                String.valueOf(order.getId()),
                "ORDER_CONFIRMED",
                outboxPayload
        );
        outboxEventRepository.save(outboxEvent);
        System.out.println("📦 Outbox Event Saved: " + outboxEvent.getId());
        sseService.broadcastLog("📦 [Outbox] OutboxEvent dual-write complete, ID: " + outboxEvent.getId());

        // ─── STEP 3: Broadcast to SSE Dashboard ───
        String ssePayload = String.format(
                "{\"orderId\":%d,\"userId\":%d,\"productId\":%d,\"status\":\"queued\",\"amount\":%.2f,\"timestamp\":\"%s\"}",
                order.getId(), userId, productId, product.getPrice(), order.getOrderTime()
        );
        sseService.broadcastOrder(ssePayload);
        sseService.broadcastLog("📡 [SSE] Order queued event broadcasted to live feed.");
    }
}