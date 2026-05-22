package com.cognizant.insurancenavigator.session;

import com.cognizant.insurancenavigator.dto.PolicySummaryCard;
import com.cognizant.insurancenavigator.safety.PhiAware;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Getter
public final class SessionState {

    private final String sessionId;

    @Setter
    @PhiAware
    private PolicySummaryCard policy;

    @Setter
    @PhiAware
    private String memberIdInternal;

    private final List<QnATurn> qnaHistory = new ArrayList<>();

    private final Map<ProfilingQuestion, String> profilingAnswers = new EnumMap<>(ProfilingQuestion.class);

    private final Instant createdAt;

    @Setter
    private volatile Instant lastAccessedAt;

    @Setter
    private volatile SessionPhase phase = SessionPhase.IDLE;

    public SessionState(String sessionId) {
        this.sessionId = sessionId;
        Instant now = Instant.now();
        this.createdAt = now;
        this.lastAccessedAt = now;
    }

    public void touch() {
        this.lastAccessedAt = Instant.now();
    }

    public void appendTurn(QnATurn turn) {
        qnaHistory.add(turn);
    }
}
