package com.cognizant.insurancenavigator.agents;

import com.cognizant.insurancenavigator.dto.AgentEvent;
import com.cognizant.insurancenavigator.session.SessionState;

import java.util.function.Consumer;

/**
 * One conversational agent. Handles a user turn by emitting AgentEvents through the
 * sink. The sink writes the events to the SseEmitter on the request thread.
 *
 * Note: the structure spec called for a Flux&lt;AgentEvent&gt; return, but the rest of the
 * stack is Spring MVC (not WebFlux), so we use a Consumer sink to avoid pulling Reactor
 * in just for this signature (rule 8.2).
 */
public interface Agent {
    void handle(String userMessage, SessionState session, Consumer<AgentEvent> emit);
}
