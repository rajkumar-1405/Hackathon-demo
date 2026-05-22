package com.cognizant.insurancenavigator.orchestrator;

import com.cognizant.insurancenavigator.agents.Agent;
import com.cognizant.insurancenavigator.agents.RecommenderAgent;
import com.cognizant.insurancenavigator.dto.AgentEvent;
import com.cognizant.insurancenavigator.session.SessionPhase;
import com.cognizant.insurancenavigator.session.SessionState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

@Component
@RequiredArgsConstructor
public class Orchestrator {

    private final IntentClassifier classifier;
    private final AgentDispatcher dispatcher;
    private final RecommenderAgent recommenderAgent;

    public void handle(String userMessage, SessionState session, Consumer<AgentEvent> emit) {
        // Mid-recommend-flow: route user's answer straight to the recommender, bypassing
        // the classifier (M3 risk mitigation in milestones.md).
        if (session.getPhase() == SessionPhase.RECOMMENDING) {
            recommenderAgent.handle(userMessage, session, emit);
            return;
        }

        Intent intent = classifier.classify(userMessage);
        Agent agent = dispatcher.agentFor(intent);
        if (agent != null) {
            agent.handle(userMessage, session, emit);
            return;
        }

        handleInline(intent, session, emit);
    }

    private void handleInline(Intent intent, SessionState session, Consumer<AgentEvent> emit) {
        emit.accept(AgentEvent.meta(intent.name(), "Orchestrator"));
        String text = switch (intent) {
            case SMALLTALK -> session.getPolicy() == null
                    ? "Hi! Enter your Member ID (for example, MID-ACTIVE-001) to view your policy, or ask me to recommend a plan."
                    : "I'm here to help. Ask about a specific treatment, your renewal options, or a plan recommendation.";
            default -> "Sorry, I didn't catch that. Could you rephrase?";
        };
        emit.accept(AgentEvent.textDelta(text));
        emit.accept(AgentEvent.done());
    }
}
