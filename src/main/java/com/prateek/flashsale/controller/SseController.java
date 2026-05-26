package com.prateek.flashsale.controller;

import com.prateek.flashsale.service.SseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
@Tag(name = "SSE Stream", description = "Real-time Server-Sent Events for order updates and backend logs")
public class SseController {

    @Autowired
    private SseService sseService;

    @GetMapping(value = "/stream/orders", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Order Stream", description = "Subscribe to real-time order processing updates via SSE")
    public SseEmitter streamOrders() {
        return sseService.createOrderEmitter();
    }

    @GetMapping(value = "/stream/logs", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Log Stream", description = "Subscribe to real-time backend execution logs via SSE")
    public SseEmitter streamLogs() {
        return sseService.createLogEmitter();
    }
}
