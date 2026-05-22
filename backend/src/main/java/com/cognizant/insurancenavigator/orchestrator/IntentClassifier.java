package com.cognizant.insurancenavigator.orchestrator;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.cognizant.insurancenavigator.agents.PromptLoader;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class IntentClassifier {

    private static final Logger log = LoggerFactory.getLogger(IntentClassifier.class);
    private static final String MODEL = "claude-haiku-4-5-20251001";
    private static final Intent FALLBACK = Intent.LOOKUP;

    private final AnthropicClient anthropicClient;
    private final PromptLoader promptLoader;

    public Intent classify(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return FALLBACK;
        }

        Intent quick = quickRule(userMessage);
        if (quick != null) {
            return quick;
        }

        try {
            MessageCreateParams params = MessageCreateParams.builder()
                    .model(MODEL)
                    .maxTokens(16L)
                    .system(promptLoader.load("classifier"))
                    .addUserMessage(userMessage)
                    .build();

            Message response = anthropicClient.messages().create(params);
            String text = extractText(response);
            return parseLabel(text);
        } catch (Exception e) {
            log.warn("Classifier call failed ({}); using rule-based fallback", e.getClass().getSimpleName());
            return ruleClassify(userMessage);
        }
    }

    /**
     * Deterministic keyword-based fallback. Used when the Haiku call fails (e.g. when
     * ANTHROPIC_API_KEY is not set). Covers the phrasings called out in M2 exit criteria.
     */
    Intent ruleClassify(String userMessage) {
        if (userMessage == null) return FALLBACK;
        String m = userMessage.trim().toLowerCase();
        if (m.isEmpty()) return FALLBACK;

        if (m.toUpperCase().startsWith("MID-")) return Intent.LOOKUP;

        if (isGreetingOrThanks(m)) return Intent.SMALLTALK;

        if (containsAny(m, "renew", "expir", "grace period")) return Intent.RENEWAL;

        boolean planContext = m.contains("plan") || m.contains("policy");
        boolean changeVerb = containsAny(m, "change", "switch", "modify", "upgrade", "swap", "replace");
        if (planContext && changeVerb) {
            return Intent.RECOMMEND;
        }

        if (containsAny(m, "recommend", "suggest a plan", "which plan", "find a plan",
                "find me a plan", "compare plan", "best plan", "plan recommendation",
                "improve", "improvement", "better plan", "better cover", "better coverage",
                "new plan", "another plan", "different plan")) {
            return Intent.RECOMMEND;
        }

        if (containsAny(m, "look up", "lookup", "pull up", "view my policy",
                "check my policy", "show my policy")) return Intent.LOOKUP;

        if (containsAny(m, "covered", "coverage", "sub-limit", "sub limit", "sublimit",
                "pre-auth", "pre auth", "preauth", "preauthor", "waiting period",
                "in network", "out of network", "out-of-network", "in-network",
                "network only", "claim", "cashless",
                "what about", "how about", "does it cover", "does my policy cover",
                "do they cover", "can i claim")) return Intent.COVERAGE_QNA;

        if (containsAny(m, "knee", "cataract", "maternity", "icu", "dental", "ambulance",
                "hospitalisation", "hospitalization", "bypass", "cardiac", "diabetes",
                "delivery", "intensive care", "surgery", "treatment", "procedure")) {
            return Intent.COVERAGE_QNA;
        }

        return FALLBACK;
    }

    private boolean isGreetingOrThanks(String m) {
        String[] exact = {"hi", "hello", "hey", "thanks", "thank you", "ty",
                "good morning", "good afternoon", "good evening"};
        for (String g : exact) {
            if (m.equals(g) || m.startsWith(g + " ") || m.startsWith(g + ",") || m.startsWith(g + "!")) {
                return true;
            }
        }
        return false;
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private Intent quickRule(String message) {
        String trimmed = message.trim();
        if (trimmed.toUpperCase().startsWith("MID-")) {
            return Intent.LOOKUP;
        }
        return null;
    }

    Intent parseLabel(String text) {
        if (text == null) return FALLBACK;
        String upper = text.trim().toUpperCase();
        for (Intent intent : Intent.values()) {
            if (upper.contains(intent.name())) {
                return intent;
            }
        }
        return FALLBACK;
    }

    private String extractText(Message response) {
        if (response == null || response.content() == null) return "";
        StringBuilder sb = new StringBuilder();
        for (ContentBlock block : response.content()) {
            block.text().ifPresent(t -> sb.append(t.text()));
        }
        return sb.toString();
    }
}
