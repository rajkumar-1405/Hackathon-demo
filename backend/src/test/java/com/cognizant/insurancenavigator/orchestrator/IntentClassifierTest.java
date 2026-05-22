package com.cognizant.insurancenavigator.orchestrator;

import com.anthropic.client.AnthropicClient;
import com.cognizant.insurancenavigator.agents.PromptLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

class IntentClassifierTest {

    private AnthropicClient client;
    private PromptLoader prompts;
    private IntentClassifier classifier;

    @BeforeEach
    void setUp() {
        client = mock(AnthropicClient.class, RETURNS_DEEP_STUBS);
        prompts = new PromptLoader() {
            @Override
            public String load(String name) {
                return "classifier prompt for test";
            }
        };
        classifier = new IntentClassifier(client, prompts);
    }

    @Test
    void quickRuleMatchesMemberIdWithoutCallingClaude() {
        Mockito.verifyNoInteractions(client);
        assertEquals(Intent.LOOKUP, classifier.classify("MID-ACTIVE-001"));
        Mockito.verifyNoInteractions(client);
    }

    @Test
    void quickRuleHandlesLowercaseAndWhitespace() {
        assertEquals(Intent.LOOKUP, classifier.classify("  mid-active-001  "));
    }

    @Test
    void parseLabelMatchesEachIntent() {
        assertEquals(Intent.LOOKUP, classifier.parseLabel("LOOKUP"));
        assertEquals(Intent.COVERAGE_QNA, classifier.parseLabel("COVERAGE_QNA"));
        assertEquals(Intent.RENEWAL, classifier.parseLabel("RENEWAL"));
        assertEquals(Intent.RECOMMEND, classifier.parseLabel("RECOMMEND"));
        assertEquals(Intent.SMALLTALK, classifier.parseLabel("SMALLTALK"));
    }

    @Test
    void parseLabelToleratesNoise() {
        assertEquals(Intent.COVERAGE_QNA, classifier.parseLabel("Label: COVERAGE_QNA"));
        assertEquals(Intent.RENEWAL, classifier.parseLabel("renewal"));
        assertEquals(Intent.RECOMMEND, classifier.parseLabel("\nRECOMMEND\n"));
    }

    @Test
    void parseLabelFallsBackOnNonsense() {
        assertEquals(Intent.LOOKUP, classifier.parseLabel(""));
        assertEquals(Intent.LOOKUP, classifier.parseLabel("dunno"));
        assertEquals(Intent.LOOKUP, classifier.parseLabel(null));
    }

    @Test
    void classifyFallsBackToLookupOnEmptyMessage() {
        assertEquals(Intent.LOOKUP, classifier.classify(""));
        assertEquals(Intent.LOOKUP, classifier.classify(null));
        Mockito.verifyNoInteractions(client);
    }

    @Test
    void ruleClassifyCoversM2ExitCriteriaPhrasings() {
        assertEquals(Intent.LOOKUP, classifier.ruleClassify("MID-ACTIVE-001"));
        assertEquals(Intent.COVERAGE_QNA, classifier.ruleClassify("is my knee replacement covered"));
        assertEquals(Intent.RECOMMEND, classifier.ruleClassify("i want plan recommendations"));
        assertEquals(Intent.RENEWAL, classifier.ruleClassify("my policy expired what do i do"));
        assertEquals(Intent.SMALLTALK, classifier.ruleClassify("hi there"));
    }

    @Test
    void ruleClassifyCoversCoverageFollowUpPhrasings() {
        assertEquals(Intent.COVERAGE_QNA, classifier.ruleClassify("what's the sub-limit for that"));
        assertEquals(Intent.COVERAGE_QNA, classifier.ruleClassify("what if I go out of network"));
        assertEquals(Intent.COVERAGE_QNA, classifier.ruleClassify("do I need pre-auth"));
        assertEquals(Intent.COVERAGE_QNA, classifier.ruleClassify("is cataract surgery covered?"));
    }

    @Test
    void ruleClassifyCoversCommonSmalltalk() {
        assertEquals(Intent.SMALLTALK, classifier.ruleClassify("hello"));
        assertEquals(Intent.SMALLTALK, classifier.ruleClassify("thanks!"));
        assertEquals(Intent.SMALLTALK, classifier.ruleClassify("Good morning"));
    }

    @Test
    void ruleClassifyHandlesRenewalSynonyms() {
        assertEquals(Intent.RENEWAL, classifier.ruleClassify("how do I renew"));
        assertEquals(Intent.RENEWAL, classifier.ruleClassify("my policy expires soon"));
        assertEquals(Intent.RENEWAL, classifier.ruleClassify("what's the grace period"));
    }
}
