package com.cognizant.insurancenavigator.orchestrator;

import com.cognizant.insurancenavigator.agents.Agent;
import com.cognizant.insurancenavigator.agents.CoverageQnAAgent;
import com.cognizant.insurancenavigator.agents.LookupAgent;
import com.cognizant.insurancenavigator.agents.RecommenderAgent;
import com.cognizant.insurancenavigator.agents.RenewalAgent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Maps each {@link Intent} to the {@link Agent} bean that handles it.
 * SMALLTALK has no dedicated agent — the Orchestrator answers it inline.
 */
@Component
@RequiredArgsConstructor
public class AgentDispatcher {

    private final LookupAgent lookupAgent;
    private final CoverageQnAAgent coverageQnAAgent;
    private final RenewalAgent renewalAgent;
    private final RecommenderAgent recommenderAgent;

    public Agent agentFor(Intent intent) {
        return switch (intent) {
            case LOOKUP -> lookupAgent;
            case COVERAGE_QNA -> coverageQnAAgent;
            case RENEWAL -> renewalAgent;
            case RECOMMEND -> recommenderAgent;
            case SMALLTALK -> null;
        };
    }
}
