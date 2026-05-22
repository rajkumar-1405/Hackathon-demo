package com.cognizant.insurancenavigator.web;

import com.cognizant.insurancenavigator.config.CookieConfig;
import com.cognizant.insurancenavigator.session.SessionState;
import com.cognizant.insurancenavigator.session.SessionStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/session")
@RequiredArgsConstructor
public class SessionController {

    private final SessionStore sessionStore;
    private final CookieConfig cookieConfig;

    @PostMapping
    public ResponseEntity<Map<String, Object>> start(HttpServletResponse response) {
        SessionState state = sessionStore.create();
        cookieConfig.setSessionCookie(response, state.getSessionId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "welcome", "Hi! I'm your Insurance Navigator. Enter your Member ID to view your policy, or ask me to recommend a plan.",
                "sessionTtlSeconds", sessionStore.getTtl().getSeconds()
        ));
    }

    @DeleteMapping
    public ResponseEntity<Void> end(HttpServletRequest request, HttpServletResponse response) {
        String sessionId = cookieConfig.readSessionId(request);
        if (sessionId == null || sessionStore.get(sessionId).isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        sessionStore.end(sessionId);
        cookieConfig.clearSessionCookie(response);
        return ResponseEntity.noContent().build();
    }
}
