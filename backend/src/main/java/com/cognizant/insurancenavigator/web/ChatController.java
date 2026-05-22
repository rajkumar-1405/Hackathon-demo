package com.cognizant.insurancenavigator.web;

import com.cognizant.insurancenavigator.config.CookieConfig;
import com.cognizant.insurancenavigator.dto.AgentEvent;
import com.cognizant.insurancenavigator.dto.ChatRequest;
import com.cognizant.insurancenavigator.orchestrator.Orchestrator;
import com.cognizant.insurancenavigator.session.SessionState;
import com.cognizant.insurancenavigator.session.SessionStore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private static final long SSE_TIMEOUT_MS = 60_000L;

    private final SessionStore sessionStore;
    private final CookieConfig cookieConfig;
    private final Orchestrator orchestrator;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    @PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Object stream(@RequestBody ChatRequest body, HttpServletRequest request) {
        String sessionId = cookieConfig.readSessionId(request);
        Optional<SessionState> sessionOpt = sessionStore.get(sessionId);
        if (sessionOpt.isEmpty()) {
            return ResponseEntity.status(401).build();
        }

        if (body == null || body.message() == null || body.message().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        SessionState session = sessionOpt.get();
        String message = body.message();

        executor.execute(() -> runAgent(emitter, message, session));
        return emitter;
    }

    private void runAgent(SseEmitter emitter, String message, SessionState session) {
        try {
            orchestrator.handle(message, session, ev -> sendEvent(emitter, ev));
            emitter.complete();
        } catch (Exception e) {
            log.error("Agent run failed", e);
            try {
                sendEvent(emitter, AgentEvent.error("Something went wrong.", "AGENT_ERROR"));
            } catch (Exception ignore) {
            }
            emitter.completeWithError(e);
        }
    }

    private void sendEvent(SseEmitter emitter, AgentEvent ev) {
        try {
            emitter.send(SseEmitter.event()
                    .name(ev.name())
                    .data(ev.data(), MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            throw new RuntimeException("Failed to send SSE event", e);
        }
    }
}
