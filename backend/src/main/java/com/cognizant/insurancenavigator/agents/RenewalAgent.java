package com.cognizant.insurancenavigator.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.RawMessageStreamEvent;
import com.cognizant.insurancenavigator.domain.Policy;
import com.cognizant.insurancenavigator.domain.PolicyStatus;
import com.cognizant.insurancenavigator.domain.repository.PolicyRepository;
import com.cognizant.insurancenavigator.dto.AgentEvent;
import com.cognizant.insurancenavigator.dto.PolicySummaryCard;
import com.cognizant.insurancenavigator.dto.RenewalAlertCard;
import com.cognizant.insurancenavigator.orchestrator.Intent;
import com.cognizant.insurancenavigator.session.QnATurn;
import com.cognizant.insurancenavigator.session.SessionState;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@Component
@RequiredArgsConstructor
public class RenewalAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(RenewalAgent.class);
    private static final String MODEL = "claude-sonnet-4-6";

    private final AnthropicClient anthropicClient;
    private final PolicyRepository policyRepository;
    private final PromptLoader promptLoader;

    /**
     * Standalone entry: classifier routed RENEWAL to this agent. Emits the full sequence
     * (meta + narration + card + done).
     */
    @Override
    public void handle(String userMessage, SessionState session, Consumer<AgentEvent> emit) {
        emit.accept(AgentEvent.meta(Intent.RENEWAL.name(), "RenewalAgent"));

        if (session.getPolicy() == null || session.getMemberIdInternal() == null) {
            emit.accept(AgentEvent.textDelta(
                    "I don't have your policy yet. Enter your Member ID (for example MID-EXPIRED-003) " +
                    "and I'll show the renewal details."));
            emit.accept(AgentEvent.done());
            session.appendTurn(new QnATurn(Instant.now(), userMessage, "No policy in session.", null, Intent.RENEWAL));
            return;
        }

        Optional<Policy> policyOpt = policyRepository.findById(session.getMemberIdInternal());
        if (policyOpt.isEmpty()) {
            emit.accept(AgentEvent.textDelta("Your policy session may have expired. Please re-enter your Member ID."));
            emit.accept(AgentEvent.done());
            return;
        }
        Policy policy = policyOpt.get();
        PolicySummaryCard summary = session.getPolicy();
        RenewalAlertCard card = buildCard(policy, summary);

        streamNarration(policy, card, emit);
        emit.accept(AgentEvent.card("RENEWAL_ALERT", card));
        emit.accept(AgentEvent.quickReplies(List.of(
                "Recommend a new plan",
                "What if I let it lapse?"
        )));
        emit.accept(AgentEvent.done());

        session.appendTurn(new QnATurn(Instant.now(), userMessage,
                "Renewal guidance issued.", card, Intent.RENEWAL));
    }

    /**
     * Chained entry: called by LookupAgent in the same turn, after POLICY_SUMMARY has been
     * emitted. Skips the meta + done events (the caller still owns the turn).
     */
    public void emitChainedAlert(Policy policy, PolicySummaryCard summary, SessionState session,
                                  Consumer<AgentEvent> emit) {
        RenewalAlertCard card = buildCard(policy, summary);
        streamNarration(policy, card, emit);
        emit.accept(AgentEvent.card("RENEWAL_ALERT", card));
        session.appendTurn(new QnATurn(Instant.now(), null,
                "Renewal alert chained from lookup.", card, Intent.RENEWAL));
    }

    private RenewalAlertCard buildCard(Policy policy, PolicySummaryCard summary) {
        PolicyStatus status = summary.status();
        String urgency = computeUrgency(status, summary);
        List<String> consequences = consequencesFor(status);
        List<String> steps = renewalSteps(policy);
        return RenewalAlertCard.builder()
                .urgency(urgency)
                .daysSinceExpiry(summary.daysSinceExpiry())
                .daysToExpiry(summary.daysToExpiry())
                .gapConsequences(consequences)
                .renewalSteps(steps)
                .gracePeriodDays(policy.getGracePeriodDays())
                .renewalPortalUrl(policy.getRenewalPortalUrl())
                .build();
    }

    private String computeUrgency(PolicyStatus status, PolicySummaryCard summary) {
        if (status == PolicyStatus.EXPIRED) return "HIGH";
        if (status == PolicyStatus.NEAR_EXPIRY) {
            Long days = summary.daysToExpiry();
            return (days != null && days < 7) ? "HIGH" : "MEDIUM";
        }
        return "MEDIUM";
    }

    private List<String> consequencesFor(PolicyStatus status) {
        return switch (status) {
            case EXPIRED -> List.of(
                    "No cashless cover at network hospitals from your expiry date.",
                    "Existing waiting periods may restart on a new policy if you renew after the grace window.",
                    "Any claim filed for events after the expiry date will be rejected."
            );
            case NEAR_EXPIRY -> List.of(
                    "Cashless cover ends at midnight on the validity-end date.",
                    "Existing waiting periods carry over only if you renew before the grace window closes.",
                    "Renewing in time avoids any premium loading based on age-band changes."
            );
            default -> List.of(
                    "Lapsing cover means cashless treatment is unavailable at network hospitals.",
                    "Waiting periods may restart, delaying eligibility for specific treatments."
            );
        };
    }

    private List<String> renewalSteps(Policy policy) {
        return List.of(
                "Log in to your insurer's renewal portal at " + policy.getRenewalPortalUrl(),
                "Verify your KYC details and any existing dependants on the policy.",
                "Pay the renewal premium before the grace window closes to preserve continuity."
        );
    }

    private void streamNarration(Policy policy, RenewalAlertCard card, Consumer<AgentEvent> emit) {
        String system = promptLoader.load("system-base") + "\n\n---\n\n" + promptLoader.load("renewal-agent");
        String userBlock = buildContextBlock(policy, card);

        MessageCreateParams params = MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(300L)
                .system(system)
                .addUserMessage(userBlock)
                .build();

        try (StreamResponse<RawMessageStreamEvent> stream = anthropicClient.messages().createStreaming(params)) {
            stream.stream()
                    .flatMap(event -> event.contentBlockDelta().stream())
                    .flatMap(deltaEvent -> deltaEvent.delta().text().stream())
                    .forEach(textDelta -> emit.accept(AgentEvent.textDelta(textDelta.text())));
        } catch (Exception e) {
            log.error("RenewalAgent narration failed", e);
            emit.accept(AgentEvent.textDelta(fallbackText(card)));
        }
    }

    private String fallbackText(RenewalAlertCard card) {
        if (card.daysSinceExpiry() != null) {
            int graceLeft = (int) (card.gracePeriodDays() - card.daysSinceExpiry());
            if (graceLeft > 0) {
                return "Your policy lapsed " + card.daysSinceExpiry() + " days ago. " +
                        "You still have " + graceLeft + " days of the grace window — renewing now preserves continuity.";
            }
            return "Your policy lapsed " + card.daysSinceExpiry() + " days ago and is outside the grace window. " +
                    "Renewing now will start a fresh policy, but you can avoid a longer gap by acting today.";
        }
        if (card.daysToExpiry() != null) {
            return "Heads up — your policy expires in " + card.daysToExpiry() + " days. " +
                    "Renewing in time keeps your cover continuous.";
        }
        return "Your policy needs attention — see the renewal details below.";
    }

    private String buildContextBlock(Policy policy, RenewalAlertCard card) {
        StringBuilder sb = new StringBuilder();
        sb.append("Renewal context:\n");
        sb.append("- Insurer: ").append(policy.getInsurer()).append("\n");
        sb.append("- Plan: ").append(policy.getPlanName()).append("\n");
        sb.append("- Urgency: ").append(card.urgency()).append("\n");
        if (card.daysSinceExpiry() != null) {
            sb.append("- Days since expiry: ").append(card.daysSinceExpiry()).append("\n");
        }
        if (card.daysToExpiry() != null) {
            sb.append("- Days to expiry: ").append(card.daysToExpiry()).append("\n");
        }
        sb.append("- Grace period: ").append(card.gracePeriodDays()).append(" days\n");
        sb.append("\nNarrate this for the patient in 1–2 short sentences. Do not list the consequences or steps; they render in the card.");
        return sb.toString();
    }
}
