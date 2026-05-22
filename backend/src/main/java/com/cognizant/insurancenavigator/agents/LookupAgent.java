package com.cognizant.insurancenavigator.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.RawMessageStreamEvent;
import com.cognizant.insurancenavigator.domain.CoverageItem;
import com.cognizant.insurancenavigator.domain.Policy;
import com.cognizant.insurancenavigator.domain.PolicyStatus;
import com.cognizant.insurancenavigator.domain.repository.PolicyRepository;
import com.cognizant.insurancenavigator.dto.AgentEvent;
import com.cognizant.insurancenavigator.dto.NotFoundCard;
import com.cognizant.insurancenavigator.dto.PolicySummaryCard;
import com.cognizant.insurancenavigator.format.InrFormatter;
import com.cognizant.insurancenavigator.orchestrator.Intent;
import com.cognizant.insurancenavigator.safety.MemberIdMasker;
import com.cognizant.insurancenavigator.session.QnATurn;
import com.cognizant.insurancenavigator.session.SessionState;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@Component
@RequiredArgsConstructor
public class LookupAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(LookupAgent.class);
    private static final String MODEL = "claude-sonnet-4-6";

    private final AnthropicClient anthropicClient;
    private final PolicyRepository policyRepository;
    private final PromptLoader promptLoader;
    private final RenewalAgent renewalAgent;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void handle(String userMessage, SessionState session, Consumer<AgentEvent> emit) {
        emit.accept(AgentEvent.meta("LOOKUP", "LookupAgent"));

        String memberId = userMessage == null ? "" : userMessage.trim().toUpperCase();
        Optional<Policy> opt = policyRepository.findById(memberId);

        if (opt.isEmpty()) {
            handleNotFound(emit);
            session.appendTurn(new QnATurn(Instant.now(), userMessage, "Not found.", null, Intent.LOOKUP));
            return;
        }

        Policy policy = opt.get();
        LocalDate today = LocalDate.now();
        PolicyStatus status = policy.statusAsOf(today);
        PolicySummaryCard card = buildCard(policy, status, today);

        session.setPolicy(card);
        session.setMemberIdInternal(memberId);

        streamNarration(policy, status, card, emit);
        emit.accept(AgentEvent.card("POLICY_SUMMARY", card));
        session.appendTurn(new QnATurn(Instant.now(), userMessage, "Policy looked up.", card, Intent.LOOKUP));

        if (status == PolicyStatus.EXPIRED || status == PolicyStatus.NEAR_EXPIRY) {
            renewalAgent.emitChainedAlert(policy, card, session, emit);
        }

        emit.accept(AgentEvent.quickReplies(chipsFor(policy, status)));
        emit.accept(AgentEvent.done());
    }

    private List<String> chipsFor(Policy policy, PolicyStatus status) {
        List<String> coveredTreatments = policy.getCoverageItems().stream()
                .filter(CoverageItem::isCovered)
                .map(CoverageItem::getTreatment)
                .limit(2)
                .toList();
        List<String> chips = new java.util.ArrayList<>();
        if (status == PolicyStatus.EXPIRED || status == PolicyStatus.NEAR_EXPIRY) {
            chips.add("Recommend a better plan");
            if (!coveredTreatments.isEmpty()) {
                chips.add("Is " + coveredTreatments.get(0).toLowerCase() + " covered?");
            }
            chips.add("What if I let it expire?");
        } else {
            for (String t : coveredTreatments) {
                chips.add("Is " + t.toLowerCase() + " covered?");
            }
            chips.add("Recommend a better plan");
        }
        return chips;
    }

    private void handleNotFound(Consumer<AgentEvent> emit) {
        emit.accept(AgentEvent.textDelta(
                "I couldn't find a policy for that Member ID. " +
                "If you've mistyped it, try again — otherwise you can contact support, " +
                "or I can recommend a plan that fits your needs."));
        emit.accept(AgentEvent.card("NOT_FOUND", NotFoundCard.builder()
                .message("We couldn't find a policy for that Member ID.")
                .supportPhone("1800-XXX-XXXX")
                .supportEmail("support@example.com")
                .suggestion("Would you like me to recommend a plan instead?")
                .build()));
        emit.accept(AgentEvent.quickReplies(List.of(
                "Recommend me a plan",
                "Try MID-ACTIVE-001"
        )));
        emit.accept(AgentEvent.done());
    }

    private PolicySummaryCard buildCard(Policy policy, PolicyStatus status, LocalDate today) {
        Long daysToExpiry = null;
        Long daysSinceExpiry = null;
        if (status == PolicyStatus.EXPIRED) {
            daysSinceExpiry = ChronoUnit.DAYS.between(policy.getValidityEnd(), today);
        } else {
            daysToExpiry = ChronoUnit.DAYS.between(today, policy.getValidityEnd());
        }

        return PolicySummaryCard.builder()
                .memberIdMasked(MemberIdMasker.mask(policy.getMemberId()))
                .planName(policy.getPlanName())
                .insurer(policy.getInsurer())
                .sumInsuredInr(policy.getSumInsuredInr())
                .sumInsuredFormatted(InrFormatter.format(policy.getSumInsuredInr()))
                .validityStart(policy.getValidityStart())
                .validityEnd(policy.getValidityEnd())
                .daysToExpiry(daysToExpiry)
                .daysSinceExpiry(daysSinceExpiry)
                .premiumInr(policy.getPremiumInr())
                .premiumFormatted(InrFormatter.format(policy.getPremiumInr()))
                .networkHospitalsCount(policy.getNetworkHospitalsCount())
                .coveredCategories(parseCategories(policy.getCoveredCategoriesJson()))
                .gracePeriodDays(policy.getGracePeriodDays())
                .renewalPortalUrl(policy.getRenewalPortalUrl())
                .status(status)
                .build();
    }

    private void streamNarration(Policy policy, PolicyStatus status, PolicySummaryCard card, Consumer<AgentEvent> emit) {
        String system = promptLoader.load("system-base") + "\n\n---\n\n" + promptLoader.load("lookup-agent");
        String userBlock = buildContextBlock(policy, status, card);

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
            log.error("LookupAgent narration failed", e);
            emit.accept(AgentEvent.textDelta("Here are your policy details."));
        }
    }

    private String buildContextBlock(Policy policy, PolicyStatus status, PolicySummaryCard card) {
        StringBuilder sb = new StringBuilder();
        sb.append("Policy details:\n");
        sb.append("- Insurer: ").append(policy.getInsurer()).append("\n");
        sb.append("- Plan: ").append(policy.getPlanName()).append("\n");
        sb.append("- Status: ").append(status).append("\n");
        sb.append("- Sum insured: ").append(card.sumInsuredFormatted()).append("\n");
        sb.append("- Validity: ").append(policy.getValidityStart()).append(" to ").append(policy.getValidityEnd()).append("\n");
        if (card.daysToExpiry() != null) {
            sb.append("- Days to expiry: ").append(card.daysToExpiry()).append("\n");
        }
        if (card.daysSinceExpiry() != null) {
            sb.append("- Days since expiry: ").append(card.daysSinceExpiry()).append("\n");
            sb.append("- Grace period: ").append(policy.getGracePeriodDays()).append(" days\n");
        }
        sb.append("\nNarrate this for the patient in 1–2 short sentences. Do not echo the Member ID. ");
        sb.append("Do not repeat the sum insured, premium, or full date range — those render in the card.");
        return sb.toString();
    }

    private List<String> parseCategories(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
