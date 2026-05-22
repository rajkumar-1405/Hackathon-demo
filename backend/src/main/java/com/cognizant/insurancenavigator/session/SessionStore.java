package com.cognizant.insurancenavigator.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class SessionStore {

    private static final Logger log = LoggerFactory.getLogger(SessionStore.class);

    private final ConcurrentMap<String, SessionState> sessions = new ConcurrentHashMap<>();
    private final Duration ttl;

    public SessionStore(@Value("${inb.session.ttl-minutes:30}") int ttlMinutes) {
        this.ttl = Duration.ofMinutes(ttlMinutes);
    }

    public SessionState create() {
        String sessionId = UUID.randomUUID().toString();
        SessionState state = new SessionState(sessionId);
        sessions.put(sessionId, state);
        return state;
    }

    public Optional<SessionState> get(String sessionId) {
        if (sessionId == null) return Optional.empty();
        SessionState state = sessions.get(sessionId);
        if (state == null) return Optional.empty();
        state.touch();
        return Optional.of(state);
    }

    public void end(String sessionId) {
        if (sessionId != null) {
            sessions.remove(sessionId);
        }
    }

    public int sweepExpired() {
        Instant cutoff = Instant.now().minus(ttl);
        int before = sessions.size();
        sessions.entrySet().removeIf(e -> e.getValue().getLastAccessedAt().isBefore(cutoff));
        int removed = before - sessions.size();
        if (removed > 0) {
            log.info("Session sweeper evicted {} expired session(s)", removed);
        }
        return removed;
    }

    public int activeCount() {
        return sessions.size();
    }

    public Duration getTtl() {
        return ttl;
    }
}
