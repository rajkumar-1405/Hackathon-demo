package com.cognizant.insurancenavigator.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.RawMessageStreamEvent;
import com.cognizant.insurancenavigator.domain.CoverageItem;
import com.cognizant.insurancenavigator.domain.Policy;
import com.cognizant.insurancenavigator.domain.repository.PolicyRepository;
import com.cognizant.insurancenavigator.dto.AgentEvent;
import com.cognizant.insurancenavigator.dto.CoverageDetermination;
import com.cognizant.insurancenavigator.format.InrFormatter;
import com.cognizant.insurancenavigator.orchestrator.Intent;
import com.cognizant.insurancenavigator.session.QnATurn;
import com.cognizant.insurancenavigator.session.SessionState;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@Component
@RequiredArgsConstructor
public class CoverageQnAAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(CoverageQnAAgent.class);
    private static final String MODEL = "claude-sonnet-4-6";

    private final AnthropicClient anthropicClient;
    private final PolicyRepository policyRepository;
    private final PromptLoader promptLoader;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void handle(String userMessage, SessionState session, Consumer<AgentEvent> emit) {
        emit.accept(AgentEvent.meta(Intent.COVERAGE_QNA.name(), "CoverageQnAAgent"));

        if (session.getPolicy() == null || session.getMemberIdInternal() == null) {
            emit.accept(AgentEvent.textDelta(
                    "I don't have your policy yet. Enter your Member ID (for example MID-ACTIVE-001) " +
                    "and then ask me about a specific treatment."));
            emit.accept(AgentEvent.done());
            session.appendTurn(new QnATurn(Instant.now(), userMessage, "No policy in session.", null, Intent.COVERAGE_QNA));
            return;
        }

        Optional<Policy> policyOpt = policyRepository.findById(session.getMemberIdInternal());
        if (policyOpt.isEmpty()) {
            emit.accept(AgentEvent.textDelta("Your policy session may have expired. Please re-enter your Member ID."));
            emit.accept(AgentEvent.done());
            return;
        }
        Policy policy = policyOpt.get();
        List<CoverageItem> items = policy.getCoverageItems();

        CoverageDetermination card = resolveCoverage(userMessage, items, session);
        if (card == null) {
            emit.accept(AgentEvent.textDelta(
                    "I couldn't tell which treatment you're asking about. Try naming it — for example, " +
                    "\"is knee replacement covered?\" or \"what's the sub-limit for cataract?\"."));
            emit.accept(AgentEvent.done());
            session.appendTurn(new QnATurn(Instant.now(), userMessage, "No treatment matched.", null, Intent.COVERAGE_QNA));
            return;
        }

        streamNarration(policy, card, userMessage, emit);
        emit.accept(AgentEvent.card("COVERAGE_DETERMINATION", card));
        emit.accept(AgentEvent.quickReplies(chipsForCoverage(card, userMessage)));
        emit.accept(AgentEvent.done());

        session.appendTurn(new QnATurn(Instant.now(), userMessage,
                card.covered() ? "Covered." : "Not covered.", card, Intent.COVERAGE_QNA));
    }

    private List<String> chipsForCoverage(CoverageDetermination card, String lastMessage) {
        String lower = lastMessage == null ? "" : lastMessage.toLowerCase();
        if (!card.covered()) {
            return List.of("Recommend a plan that covers it", "What's covered under my policy?");
        }
        List<String> all = new java.util.ArrayList<>();
        if (!lower.contains("sub-limit") && !lower.contains("sub limit")) {
            all.add("What's the sub-limit?");
        }
        if (!lower.contains("pre-auth") && !lower.contains("pre auth")) {
            all.add("Is pre-auth needed?");
        }
        if (!lower.contains("out of network") && !lower.contains("out-of-network")) {
            all.add("What if I go out of network?");
        }
        if (card.waitingPeriodMonths() > 0 && !lower.contains("waiting")) {
            all.add("What about the waiting period?");
        }
        if (all.size() > 3) {
            return all.subList(0, 3);
        }
        return all;
    }

    /**
     * Resolves the user's message to a CoverageDetermination card, in priority order:
     *   1. Enumerated CoverageItem match on the policy (treatment name or alias).
     *   2. Follow-up phrasing ("that", "it", "sub-limit", "out of network", …) — reuse
     *      the most recent CoverageDetermination card from session history. This handles
     *      both real and synthetic prior cards (rule 8.2 — single pathway).
     *   3. Extracted treatment name from the question — synthesise a Not-Covered card.
     *   4. Nothing usable — return null and let the caller emit a friendly fallback.
     */
    private CoverageDetermination resolveCoverage(String userMessage, List<CoverageItem> items, SessionState session) {
        String normalized = userMessage == null ? "" : userMessage.toLowerCase();

        Optional<CoverageItem> enumerated = matchEnumerated(normalized, items);
        if (enumerated.isPresent()) {
            return buildDetermination(enumerated.get());
        }

        if (looksLikeFollowUp(normalized)) {
            CoverageDetermination prior = mostRecentCoverageCard(session);
            if (prior != null) return prior;
        }

        String extracted = extractTreatmentName(userMessage);
        if (extracted != null) {
            return buildSyntheticNotCovered(extracted);
        }

        return null;
    }

    private Optional<CoverageItem> matchEnumerated(String normalized, List<CoverageItem> items) {
        List<CoverageItem> byLengthDesc = items.stream()
                .sorted(Comparator.comparingInt((CoverageItem c) -> c.getTreatment().length()).reversed())
                .toList();
        for (CoverageItem item : byLengthDesc) {
            if (normalized.contains(item.getTreatment().toLowerCase())) {
                return Optional.of(item);
            }
            for (String alias : aliases(item)) {
                if (alias.isBlank()) continue;
                if (containsWord(normalized, alias.toLowerCase())) {
                    return Optional.of(item);
                }
            }
        }
        return Optional.empty();
    }

    private CoverageDetermination mostRecentCoverageCard(SessionState session) {
        for (int i = session.getQnaHistory().size() - 1; i >= 0; i--) {
            QnATurn t = session.getQnaHistory().get(i);
            if (t.intent() == Intent.COVERAGE_QNA && t.structuredCard() instanceof CoverageDetermination prev) {
                return prev;
            }
        }
        return null;
    }

    private boolean containsWord(String haystack, String needle) {
        int idx = haystack.indexOf(needle);
        if (idx < 0) return false;
        boolean leftOk = idx == 0 || !Character.isLetterOrDigit(haystack.charAt(idx - 1));
        int endIdx = idx + needle.length();
        boolean rightOk = endIdx >= haystack.length() || !Character.isLetterOrDigit(haystack.charAt(endIdx));
        return leftOk && rightOk;
    }

    private boolean looksLikeFollowUp(String normalized) {
        return normalized.contains(" that") || normalized.contains(" it ") || normalized.endsWith(" it")
                || normalized.contains(" again") || normalized.contains("sub-limit") || normalized.contains("sub limit")
                || normalized.contains("pre-auth") || normalized.contains("pre auth")
                || normalized.contains("out of network") || normalized.contains("in network")
                || normalized.contains("waiting period");
    }

    private List<String> aliases(CoverageItem item) {
        try {
            String json = item.getTreatmentAliasesJson();
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * Pulls a probable treatment name out of a coverage-style question when the policy's
     * enumerated coverage items didn't match. Examples it handles:
     *   "Is cosmetic surgery covered?"          → "Cosmetic surgery"
     *   "Are infertility treatments covered?"    → "Infertility treatments"
     *   "Does my policy cover hearing aids?"     → "Hearing aids"
     *   "What about LASIK?"                      → "LASIK"
     * Returns null if no plausible treatment name can be extracted.
     */
    String extractTreatmentName(String message) {
        if (message == null) return null;
        String m = message.trim().toLowerCase().replaceAll("[?.!]+$", "");
        java.util.regex.Pattern[] patterns = {
                java.util.regex.Pattern.compile("(?:is|are)\\s+(?:my\\s+|the\\s+)?(.+?)\\s+covered"),
                java.util.regex.Pattern.compile("(?:does|do)\\s+(?:my\\s+policy\\s+|they\\s+|you\\s+)?cover\\s+(.+)"),
                java.util.regex.Pattern.compile("(?:what|how)\\s+about\\s+(?:my\\s+)?(.+)"),
                java.util.regex.Pattern.compile("(?:can|will)\\s+(?:i|you|they|my policy)\\s+(?:claim|cover)\\s+(?:for\\s+)?(.+)"),
        };
        java.util.Set<String> stopwords = java.util.Set.of(
                "it", "this", "that", "them", "those", "these", "one", "any", "anything", "stuff");
        for (java.util.regex.Pattern p : patterns) {
            java.util.regex.Matcher matcher = p.matcher(m);
            if (matcher.find()) {
                String raw = matcher.group(1).trim();
                if (raw.isBlank() || raw.length() > 64) continue;
                if (stopwords.contains(raw)) continue;
                return capitaliseFirst(raw);
            }
        }
        return null;
    }

    private CoverageDetermination buildSyntheticNotCovered(String treatmentName) {
        return CoverageDetermination.builder()
                .treatment(treatmentName)
                .covered(false)
                .subLimitInr(null)
                .subLimitFormatted("Not covered")
                .preAuthRequired(false)
                .preAuthLeadHours(null)
                .waitingPeriodMonths(0)
                .waitingPeriodCleared(false)
                .networkOnly(false)
                .inNetworkNote("Not covered under this policy.")
                .outOfNetworkNote("Not covered under this policy.")
                .build();
    }

    private String capitaliseFirst(String s) {
        if (s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private CoverageDetermination buildDetermination(CoverageItem item) {
        boolean cleared = item.getWaitingPeriodMonths() == 0;
        return CoverageDetermination.builder()
                .treatment(item.getTreatment())
                .covered(item.isCovered())
                .subLimitInr(item.getSubLimitInr())
                .subLimitFormatted(InrFormatter.formatNullable(item.getSubLimitInr()))
                .preAuthRequired(item.isPreAuthRequired())
                .preAuthLeadHours(item.getPreAuthLeadHours())
                .waitingPeriodMonths(item.getWaitingPeriodMonths())
                .waitingPeriodCleared(cleared)
                .networkOnly(item.isNetworkOnly())
                .inNetworkNote(item.getInNetworkNote())
                .outOfNetworkNote(item.getOutOfNetworkNote())
                .build();
    }

    private void streamNarration(Policy policy, CoverageDetermination card, String userMessage, Consumer<AgentEvent> emit) {
        String system = promptLoader.load("system-base") + "\n\n---\n\n" + promptLoader.load("coverage-qna-agent");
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
            log.error("CoverageQnAAgent narration failed", e);
            emit.accept(AgentEvent.textDelta(fallbackNarration(card, userMessage)));
        }
    }

    /**
     * Question-aware fallback used when the Claude call fails (e.g. no ANTHROPIC_API_KEY).
     * Picks a focused one-liner based on what the user actually asked, so follow-ups
     * don't all read identically. Real Claude would do better — this just makes the
     * key-less demo less repetitive.
     */
    String fallbackNarration(CoverageDetermination card, String userMessage) {
        String m = userMessage == null ? "" : userMessage.toLowerCase();
        String t = card.treatment();

        if (!card.covered()) {
            return t + " isn't covered under this policy. If you'd like a plan that covers it, ask me to recommend one.";
        }
        if (containsAny(m, "sub-limit", "sub limit", "sublimit", "limit", "how much", "cap")) {
            return card.subLimitInr() == null
                    ? "There's no specific sub-limit on " + t + " — it's covered up to your full sum insured."
                    : "The sub-limit for " + t + " is " + card.subLimitFormatted() + ".";
        }
        if (containsAny(m, "pre-auth", "pre auth", "preauth", "preauthor", "authorisation", "authorization")) {
            return card.preAuthRequired()
                    ? "Yes — pre-authorisation is required " + card.preAuthLeadHours() + " hours before admission for " + t + "."
                    : "No pre-authorisation is required for " + t + ".";
        }
        if (containsAny(m, "waiting", "wait period")) {
            if (card.waitingPeriodMonths() == 0) return t + " has no waiting period — you're covered from day one.";
            return t + " has a " + card.waitingPeriodMonths() + "-month waiting period" +
                    (card.waitingPeriodCleared() ? ", which is cleared on your policy." : ", which is still pending.");
        }
        if (containsAny(m, "out of network", "out-of-network", "outside network", "non-network")) {
            return card.networkOnly()
                    ? t + " is covered at network hospitals only — out-of-network treatment isn't reimbursed."
                    : "Out of network: " + card.outOfNetworkNote();
        }
        if (containsAny(m, "in network", "in-network", "cashless", "network")) {
            return "In-network: " + card.inNetworkNote();
        }
        return "Yes — " + t + " is covered. The details are below.";
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) if (haystack.contains(n)) return true;
        return false;
    }

    private String buildContextBlock(Policy policy, CoverageDetermination card) {
        StringBuilder sb = new StringBuilder();
        sb.append("Patient context:\n");
        sb.append("- Insurer: ").append(policy.getInsurer()).append("\n");
        sb.append("- Plan: ").append(policy.getPlanName()).append("\n\n");
        sb.append("Treatment determination:\n");
        sb.append("- Treatment: ").append(card.treatment()).append("\n");
        sb.append("- Covered: ").append(card.covered()).append("\n");
        sb.append("- Sub-limit: ").append(card.subLimitFormatted()).append("\n");
        sb.append("- Pre-authorisation: ")
                .append(card.preAuthRequired() ? ("Required, " + card.preAuthLeadHours() + " hours lead time") : "Not required")
                .append("\n");
        sb.append("- Waiting period: ")
                .append(card.waitingPeriodMonths() == 0 ? "None (immediately covered)" :
                        (card.waitingPeriodMonths() + " months — " + (card.waitingPeriodCleared() ? "cleared" : "still pending")))
                .append("\n");
        sb.append("- Network-only: ").append(card.networkOnly()).append("\n");
        sb.append("- In-network note: ").append(card.inNetworkNote()).append("\n");
        sb.append("- Out-of-network note: ").append(card.outOfNetworkNote()).append("\n");
        sb.append("\nNarrate this in 1–2 short sentences. Do not repeat the structured fields; they render in a card.");
        return sb.toString();
    }
}
