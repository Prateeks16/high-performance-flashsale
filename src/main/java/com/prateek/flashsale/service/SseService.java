package com.prateek.flashsale.service;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class SseService {

    // Thread-safe lists of active SSE connections
    private final List<SseEmitter> orderEmitters = new CopyOnWriteArrayList<>();
    private final List<SseEmitter> logEmitters = new CopyOnWriteArrayList<>();

    public SseEmitter createOrderEmitter() {
        return createEmitter(orderEmitters, "Order");
    }

    public SseEmitter createLogEmitter() {
        return createEmitter(logEmitters, "Log");
    }

    private SseEmitter createEmitter(List<SseEmitter> list, String type) {
        SseEmitter emitter = new SseEmitter(300_000L); // 5 minutes

        emitter.onCompletion(() -> {
            list.remove(emitter);
            System.out.println("📡 [SSE] " + type + " client disconnected (completion). Active: " + list.size());
        });

        emitter.onTimeout(() -> {
            list.remove(emitter);
            emitter.complete();
            System.out.println("📡 [SSE] " + type + " client disconnected (timeout). Active: " + list.size());
        });

        emitter.onError(e -> {
            list.remove(emitter);
            System.out.println("📡 [SSE] " + type + " client disconnected (error). Active: " + list.size());
        });

        list.add(emitter);
        System.out.println("📡 [SSE] New " + type + " client connected. Active: " + list.size());

        return emitter;
    }

    public void broadcastOrder(String jsonPayload) {
        broadcast(orderEmitters, jsonPayload, "Order");
    }

    public void broadcastLog(String message) {
        String jsonPayload = String.format("{\"timestamp\":\"%s\",\"message\":\"%s\"}", 
                java.time.LocalDateTime.now(), 
                message.replace("\"", "\\\"").replace("\n", "\\n"));
        broadcast(logEmitters, jsonPayload, "Log");
    }

    private void broadcast(List<SseEmitter> list, String jsonPayload, String type) {
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().data(jsonPayload));
            } catch (IOException e) {
                list.remove(emitter);
                System.out.println("📡 [SSE] Removed dead " + type + " emitter during broadcast. Active: " + list.size());
            }
        }
    }
}
