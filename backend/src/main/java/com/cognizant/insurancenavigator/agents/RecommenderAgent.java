package com.cognizant.insurancenavigator.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.RawMessageStreamEvent;
import com.cognizant.insurancenavigator.domain.Plan;
import com.cognizant.insurancenavigator.domain.repository.PlanRepository;
import com.cognizant.insurancenavigator.dto.AgentEvent;
import com.cognizant.insurancenavigator.dto.PlanRecommendation;
import com.cognizant.insurancenavigator.dto.PlanRecommendations;
import com.cognizant.insurancenavigator.format.InrFormatter;
import com.cognizant.insurancenavigator.orchestrator.Intent;
import com.cognizant.insurancenavigator.session.ProfilingQuestion;
import com.cognizant.insurancenavigator.session.QnATurn;
import com.cognizant.insurancenavigator.session.SessionPhase;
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
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
public class RecommenderAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(RecommenderAgent.class);
    private static final String MODEL = "claude-sonnet-4-6";

    private static final List<String> INCOME_BRACKETS = List.of("UNDER_5L", "5L_10L", "10L_25L", "25L_PLUS");

    private final AnthropicClient anthropicClient;
    private final PlanRepository planRepository;
    private final PromptLoader promptLoader;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void handle(String userMessage, SessionState session, Consumer<AgentEvent> emit) {
        emit.accept(AgentEvent.meta(Intent.RECOMMEND.name(), "RecommenderAgent"));

        boolean firstTurn = session.getPhase() != SessionPhase.RECOMMENDING;
        if (firstTurn) {
            session.getProfilingAnswers().clear();
            session.setPhase(SessionPhase.RECOMMENDING);
            String leadIn = session.getPolicy() != null
                    ? "Let's see if there's a better-fitting plan than your current one."
                    : "Got it — let's find a plan.";
            emit.accept(AgentEvent.textDelta(leadIn + " " + FAMILY_SIZE_QUESTION));
            emit.accept(AgentEvent.quickReplies(chipsForQuestion(ProfilingQuestion.FAMILY_SIZE)));
            emit.accept(AgentEvent.done());
            session.appendTurn(new QnATurn(Instant.now(), userMessage, "Started recommend flow.", null, Intent.RECOMMEND));
            return;
        }

        ProfilingQuestion answering = nextQuestion(session);
        if (answering == null) {
            emitRecommendations(session, emit);
            return;
        }

        String parsed = parseAnswer(answering, userMessage);
        if (parsed == null) {
            emit.accept(AgentEvent.textDelta("I didn't quite catch that. " + questionText(answering)));
            emit.accept(AgentEvent.quickReplies(chipsForQuestion(answering)));
            emit.accept(AgentEvent.done());
            return;
        }
        session.getProfilingAnswers().put(answering, parsed);

        ProfilingQuestion next = nextQuestion(session);
        if (next == null) {
            emitRecommendations(session, emit);
        } else {
            emit.accept(AgentEvent.textDelta(questionText(next)));
            emit.accept(AgentEvent.quickReplies(chipsForQuestion(next)));
            emit.accept(AgentEvent.done());
            session.appendTurn(new QnATurn(Instant.now(), userMessage, "Captured " + answering + " = " + parsed, null, Intent.RECOMMEND));
        }
    }

    private List<String> chipsForQuestion(ProfilingQuestion q) {
        return switch (q) {
            case FAMILY_SIZE -> List.of("Just me", "Self+spouse", "Family of 4", "Family of 5+");
            case INCOME_BRACKET -> List.of("Under ₹5L", "₹5-10L", "₹10-25L", "Above ₹25L");
            case HEALTH_CONCERN -> List.of("None", "Diabetes", "Cardiac", "Maternity");
        };
    }

    private ProfilingQuestion nextQuestion(SessionState session) {
        Map<ProfilingQuestion, String> a = session.getProfilingAnswers();
        if (!a.containsKey(ProfilingQuestion.FAMILY_SIZE)) return ProfilingQuestion.FAMILY_SIZE;
        if (!a.containsKey(ProfilingQuestion.INCOME_BRACKET)) return ProfilingQuestion.INCOME_BRACKET;
        if (!a.containsKey(ProfilingQuestion.HEALTH_CONCERN)) return ProfilingQuestion.HEALTH_CONCERN;
        return null;
    }

    private static final String FAMILY_SIZE_QUESTION =
            "First, who needs cover: just yourself, self+spouse, a family of 3–4, or a family of 5+?";

    private String questionText(ProfilingQuestion q) {
        return switch (q) {
            case FAMILY_SIZE -> "Got it — let's find a plan. " + FAMILY_SIZE_QUESTION;
            case INCOME_BRACKET -> "Thanks. What's your annual household income — under ₹5 lakh, ₹5–10 lakh, ₹10–25 lakh, or above ₹25 lakh?";
            case HEALTH_CONCERN -> "Last one. Any primary health concern to weigh — none, diabetes, cardiac, maternity-planning, or senior-care?";
        };
    }

    String parseAnswer(ProfilingQuestion q, String message) {
        if (message == null) return null;
        String m = message.toLowerCase().trim();
        if (m.isEmpty()) return null;

        return switch (q) {
            case FAMILY_SIZE -> parseFamilySize(m);
            case INCOME_BRACKET -> parseIncomeBracket(m);
            case HEALTH_CONCERN -> parseHealthConcern(m);
        };
    }

    private String parseFamilySize(String m) {
        if (m.contains("5+") || m.contains("five plus") || m.contains("more than 5") || m.contains("6") || m.contains("7")) return "5+";
        if (m.contains("3-4") || m.contains("3 to 4") || m.contains("family of 3") || m.contains("family of 4")
                || m.contains("kids") || m.contains("children") || m.equals("3") || m.equals("4")) return "3-4";
        if (m.contains("self+spouse") || m.contains("self and spouse") || m.contains("spouse") || m.contains("partner")
                || m.contains("two") || m.equals("2")) return "2";
        if (m.contains("just me") || m.contains("self") || m.contains("only me") || m.contains("alone") || m.equals("1") || m.equals("one")) return "1";
        return null;
    }

    private String parseIncomeBracket(String m) {
        if (m.contains("25l+") || m.contains("above 25") || m.contains("more than 25") || m.contains("over 25") || m.contains("25 plus")
                || m.contains("30l") || m.contains("50l") || m.contains("75l") || m.contains("1cr") || m.contains("crore")) return "25L_PLUS";
        if (m.contains("10-25") || m.contains("10 to 25") || m.contains("15l") || m.contains("20l") || m.contains("10l-25l")) return "10L_25L";
        if (m.contains("5-10") || m.contains("5 to 10") || m.contains("5l-10l") || m.contains("10l") || m.contains("8l") || m.contains("7l")) return "5L_10L";
        if (m.contains("under 5") || m.contains("less than 5") || m.contains("below 5") || m.contains("3l") || m.contains("4l") || m.contains("under5l") || m.contains("5l or less")) return "UNDER_5L";
        if (m.contains("5l")) return "5L_10L";
        return null;
    }

    private String parseHealthConcern(String m) {
        if (m.contains("none") || m.contains("nothing") || m.contains("healthy") || m.contains("no concern")) return "none";
        if (m.contains("diabet")) return "diabetes";
        if (m.contains("cardiac") || m.contains("heart") || m.contains("bypass")) return "cardiac";
        if (m.contains("maternity") || m.contains("pregnan") || m.contains("delivery") || m.contains("baby")) return "maternity";
        if (m.contains("senior") || m.contains("elder") || m.contains("60+") || m.contains("70+") || m.contains("old")) return "senior-care";
        return null;
    }

    private void emitRecommendations(SessionState session, Consumer<AgentEvent> emit) {
        Map<ProfilingQuestion, String> answers = session.getProfilingAnswers();
        int familySize = familySizeAsInt(answers.get(ProfilingQuestion.FAMILY_SIZE));
        String income = answers.get(ProfilingQuestion.INCOME_BRACKET);
        String concern = answers.get(ProfilingQuestion.HEALTH_CONCERN);

        List<Plan> all = planRepository.findAll();
        List<Plan> ranked = rankPlans(all, familySize, income, concern);
        List<PlanRecommendation> recs = IntStream.range(0, Math.min(3, ranked.size()))
                .mapToObj(i -> toRecommendation(ranked.get(i), i + 1, familySize, concern))
                .toList();
        PlanRecommendations payload = new PlanRecommendations(recs);

        streamNarration(answers, recs, emit);
        emit.accept(AgentEvent.card("PLAN_RECOMMENDATIONS", payload));
        emit.accept(AgentEvent.quickReplies(List.of("Email me a summary")));
        emit.accept(AgentEvent.done());

        session.setPhase(SessionPhase.IDLE);
        session.appendTurn(new QnATurn(Instant.now(), null, "Recommendations issued.", payload, Intent.RECOMMEND));
    }

    private int familySizeAsInt(String code) {
        return switch (code == null ? "" : code) {
            case "1" -> 1;
            case "2" -> 2;
            case "3-4" -> 4;
            case "5+" -> 6;
            default -> 2;
        };
    }

    List<Plan> rankPlans(List<Plan> all, int familySize, String income, String concern) {
        List<Plan> filtered = all.stream()
                .filter(p -> familySize >= p.getMinFamilySize() && familySize <= p.getMaxFamilySize())
                .filter(p -> incomeMeetsMin(p.getMinIncomeBracket(), income))
                .toList();
        if (filtered.size() < 3) {
            filtered = all.stream()
                    .filter(p -> incomeMeetsMin(p.getMinIncomeBracket(), income))
                    .toList();
        }
        if (filtered.size() < 3) {
            filtered = all;
        }
        return filtered.stream()
                .sorted(Comparator.comparingDouble((Plan p) -> -score(p, concern)))
                .toList();
    }

    private boolean incomeMeetsMin(String planMin, String userIncome) {
        int planIdx = INCOME_BRACKETS.indexOf(planMin);
        int userIdx = INCOME_BRACKETS.indexOf(userIncome);
        if (planIdx < 0 || userIdx < 0) return true;
        return userIdx >= planIdx;
    }

    double score(Plan p, String concern) {
        double s = 0;
        List<String> strongFor = parseStringList(p.getStrongForJson());
        if (concern != null && !"none".equals(concern) && strongFor.contains(concern)) s += 100;
        if (strongFor.contains("general")) s += 8;
        double ratio = p.getAnnualPremiumInr() == 0 ? 0 : (double) p.getSumInsuredInr() / p.getAnnualPremiumInr();
        s += ratio * 0.5;
        return s;
    }

    private PlanRecommendation toRecommendation(Plan p, int rank, int familySize, String concern) {
        List<String> features = parseStringList(p.getKeyFeaturesJson());
        List<String> top3Features = features.size() > 3 ? features.subList(0, 3) : features;
        return PlanRecommendation.builder()
                .rank(rank)
                .planName(p.getPlanName())
                .insurer(p.getInsurer())
                .annualPremiumInr(p.getAnnualPremiumInr())
                .annualPremiumFormatted(InrFormatter.format(p.getAnnualPremiumInr()))
                .sumInsuredInr(p.getSumInsuredInr())
                .sumInsuredFormatted(InrFormatter.format(p.getSumInsuredInr()))
                .keyFeatures(top3Features)
                .justification(buildJustification(p, familySize, concern))
                .build();
    }

    private String buildJustification(Plan p, int familySize, String concern) {
        List<String> strongFor = parseStringList(p.getStrongForJson());
        if (concern != null && !"none".equals(concern) && strongFor.contains(concern)) {
            return "Strong fit for your " + humaniseConcern(concern) + " priority.";
        }
        if (p.isFamilyFloater() && familySize >= 3) {
            return "Family floater that covers up to " + p.getMaxFamilySize() + " members on one premium.";
        }
        if (p.getSumInsuredInr() >= 1_000_000 && p.getAnnualPremiumInr() <= 25000) {
            return "Generous " + InrFormatter.format(p.getSumInsuredInr()) + " sum insured for the premium.";
        }
        if (strongFor.contains("general")) {
            return "Solid general-purpose cover within your budget.";
        }
        return "Reliable everyday cover with the features you care about.";
    }

    private String humaniseConcern(String concern) {
        return switch (concern) {
            case "diabetes" -> "diabetes-management";
            case "cardiac" -> "cardiac";
            case "maternity" -> "maternity";
            case "senior-care" -> "senior-care";
            default -> concern;
        };
    }

    private void streamNarration(Map<ProfilingQuestion, String> answers, List<PlanRecommendation> recs, Consumer<AgentEvent> emit) {
        String system = promptLoader.load("system-base") + "\n\n---\n\n" + promptLoader.load("recommender-agent");
        String userBlock = buildContextBlock(answers, recs);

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
            log.error("RecommenderAgent narration failed", e);
            emit.accept(AgentEvent.textDelta(
                    "Here are three plans ranked for your needs. The comparison below shows the trade-offs side by side."));
        }
    }

    private String buildContextBlock(Map<ProfilingQuestion, String> answers, List<PlanRecommendation> recs) {
        StringBuilder sb = new StringBuilder();
        sb.append("Patient profile:\n");
        sb.append("- Family size: ").append(answers.get(ProfilingQuestion.FAMILY_SIZE)).append("\n");
        sb.append("- Income bracket: ").append(answers.get(ProfilingQuestion.INCOME_BRACKET)).append("\n");
        sb.append("- Primary concern: ").append(answers.get(ProfilingQuestion.HEALTH_CONCERN)).append("\n\n");
        sb.append("Ranked plans:\n");
        for (PlanRecommendation rec : recs) {
            sb.append("#").append(rec.rank()).append(" ")
                    .append(rec.insurer()).append(" — ").append(rec.planName())
                    .append(", ").append(rec.annualPremiumFormatted()).append(" premium")
                    .append(", ").append(rec.sumInsuredFormatted()).append(" cover")
                    .append("\n");
        }
        sb.append("\nNarrate this in 1–2 short sentences. Do not list each plan in prose — they render in a card.");
        return sb.toString();
    }

    private List<String> parseStringList(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
