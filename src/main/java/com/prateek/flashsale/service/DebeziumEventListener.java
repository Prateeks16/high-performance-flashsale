package com.prateek.flashsale.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.debezium.engine.ChangeEvent;
import io.debezium.engine.DebeziumEngine;
import io.debezium.engine.format.Json;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.SmartLifecycle;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class DebeziumEventListener implements SmartLifecycle {

    private final Properties debeziumProperties;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final SseService sseService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private DebeziumEngine<ChangeEvent<String, String>> engine;
    private volatile boolean running = false;

    @Autowired
    public DebeziumEventListener(@Qualifier("debeziumProperties") Properties debeziumProperties,
                                  KafkaTemplate<String, String> kafkaTemplate,
                                  SseService sseService) {
        this.debeziumProperties = debeziumProperties;
        this.kafkaTemplate = kafkaTemplate;
        this.sseService = sseService;
    }

    @Override
    public void start() {
        this.engine = DebeziumEngine.create(Json.class)
                .using(debeziumProperties)
                .notifying(this::handleChangeEvent)
                .build();

        executor.execute(engine);
        running = true;
        System.out.println("🔄 [CDC] Debezium engine started — watching outbox table");
    }

    private void handleChangeEvent(ChangeEvent<String, String> event) {
        try {
            if (event.value() == null) {
                return; // Tombstone event, skip
            }

            JsonNode eventNode = objectMapper.readTree(event.value());
            JsonNode payload = eventNode.get("payload");

            if (payload == null) return;

            String operation = payload.get("op").asText();

            // Only process INSERT operations (new outbox entries)
            if ("c".equals(operation)) {
                JsonNode after = payload.get("after");
                if (after == null) return;

                String aggregateId = after.get("aggregate_id").asText();
                String outboxPayload = after.get("payload").asText();

                sseService.broadcastLog("🔄 [CDC] Debezium captured PostgreSQL WAL INSERT event on public.outbox for aggregateId: " + aggregateId);

                kafkaTemplate.send("orders_verified", aggregateId, outboxPayload);
                System.out.println("✅ [CDC] Forwarded outbox event to orders_verified — aggregateId: " + aggregateId);
                sseService.broadcastLog("✅ [CDC] Successfully forwarded outbox payload to Kafka 'orders_verified' topic.");
            }
        } catch (Exception e) {
            System.err.println("❌ [CDC] Error processing change event: " + e.getMessage());
            sseService.broadcastLog("❌ [CDC] Error processing Debezium change event: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    public void stop() {
        try {
            if (engine != null) {
                engine.close();
            }
            executor.shutdown();
            running = false;
            System.out.println("🛑 [CDC] Debezium engine stopped");
        } catch (IOException e) {
            System.err.println("❌ [CDC] Error stopping Debezium engine: " + e.getMessage());
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE; // Start last, stop first
    }
}
