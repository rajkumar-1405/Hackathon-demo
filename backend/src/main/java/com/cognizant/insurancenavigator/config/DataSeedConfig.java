package com.cognizant.insurancenavigator.config;

import com.cognizant.insurancenavigator.domain.CoverageItem;
import com.cognizant.insurancenavigator.domain.Plan;
import com.cognizant.insurancenavigator.domain.Policy;
import com.cognizant.insurancenavigator.domain.repository.PlanRepository;
import com.cognizant.insurancenavigator.domain.repository.PolicyRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@Configuration
@RequiredArgsConstructor
public class DataSeedConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSeedConfig.class);

    private final PolicyRepository policyRepository;
    private final PlanRepository planRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostConstruct
    public void seed() {
        seedPolicies();
        seedPlans();
        log.info("Seeded H2: {} policies, {} plans", policyRepository.count(), planRepository.count());
    }

    private void seedPolicies() {
        LocalDate today = LocalDate.now();
        String activeStartDate = today.minusDays(65).toString();
        String activeEndDate = today.plusDays(300).toString();
        String nearStartDate = today.minusDays(351).toString();
        String nearExpiryDate = today.plusDays(14).toString();
        String expiredStartDate = today.minusDays(386).toString();
        String expiredDate = today.minusDays(21).toString();

        try (InputStream in = new ClassPathResource("data/policies.json").getInputStream()) {
            String raw = new String(in.readAllBytes());
            String substituted = raw
                    .replace("<ACTIVE_START_DATE>", activeStartDate)
                    .replace("<ACTIVE_END_DATE>", activeEndDate)
                    .replace("<NEAR_START_DATE>", nearStartDate)
                    .replace("<NEAR_EXPIRY_DATE>", nearExpiryDate)
                    .replace("<EXPIRED_START_DATE>", expiredStartDate)
                    .replace("<EXPIRED_DATE>", expiredDate);

            JsonNode root = objectMapper.readTree(substituted);
            for (JsonNode node : root) {
                Policy policy = parsePolicy(node);
                policyRepository.save(policy);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to seed policies", e);
        }
    }

    private void seedPlans() {
        try (InputStream in = new ClassPathResource("data/plans.json").getInputStream()) {
            JsonNode root = objectMapper.readTree(in);
            for (JsonNode node : root) {
                Plan plan = parsePlan(node);
                planRepository.save(plan);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to seed plans", e);
        }
    }

    private Policy parsePolicy(JsonNode node) {
        String memberId = node.get("memberId").asText();
        List<CoverageItem> coverage = new ArrayList<>();
        for (JsonNode c : node.get("coverage")) {
            coverage.add(CoverageItem.builder()
                    .memberId(memberId)
                    .treatment(c.get("treatment").asText())
                    .treatmentAliasesJson(arrayToJson(c.get("aliases")))
                    .covered(c.get("covered").asBoolean())
                    .subLimitInr(c.hasNonNull("subLimitInr") ? c.get("subLimitInr").asLong() : null)
                    .preAuthRequired(c.path("preAuthRequired").asBoolean(false))
                    .preAuthLeadHours(c.hasNonNull("preAuthLeadHours") ? c.get("preAuthLeadHours").asInt() : null)
                    .waitingPeriodMonths(c.path("waitingPeriodMonths").asInt(0))
                    .networkOnly(c.path("networkOnly").asBoolean(false))
                    .inNetworkNote(c.path("inNetworkNote").asText(""))
                    .outOfNetworkNote(c.path("outOfNetworkNote").asText(""))
                    .build());
        }

        return Policy.builder()
                .memberId(memberId)
                .planName(node.get("planName").asText())
                .insurer(node.get("insurer").asText())
                .sumInsuredInr(node.get("sumInsuredInr").asLong())
                .validityStart(LocalDate.parse(node.get("validityStart").asText()))
                .validityEnd(LocalDate.parse(node.get("validityEnd").asText()))
                .premiumInr(node.get("premiumInr").asLong())
                .networkHospitalsCount(node.get("networkHospitalsCount").asInt())
                .coveredCategoriesJson(arrayToJson(node.get("coveredCategories")))
                .gracePeriodDays(node.get("gracePeriodDays").asInt())
                .renewalPortalUrl(node.get("renewalPortalUrl").asText())
                .coverageItems(coverage)
                .build();
    }

    private Plan parsePlan(JsonNode node) {
        return Plan.builder()
                .planName(node.get("planName").asText())
                .insurer(node.get("insurer").asText())
                .annualPremiumInr(node.get("annualPremiumInr").asLong())
                .sumInsuredInr(node.get("sumInsuredInr").asLong())
                .familyFloater(node.get("familyFloater").asBoolean())
                .minFamilySize(node.get("minFamilySize").asInt())
                .maxFamilySize(node.get("maxFamilySize").asInt())
                .minIncomeBracket(node.get("minIncomeBracket").asText())
                .strongForJson(arrayToJson(node.get("strongFor")))
                .keyFeaturesJson(arrayToJson(node.get("keyFeatures")))
                .waitingPeriodSummary(node.get("waitingPeriodSummary").asText())
                .build();
    }

    private String arrayToJson(JsonNode arrayNode) {
        if (arrayNode == null || arrayNode.isNull()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        Iterator<JsonNode> it = arrayNode.elements();
        boolean first = true;
        while (it.hasNext()) {
            if (!first) sb.append(",");
            sb.append("\"").append(it.next().asText().replace("\"", "\\\"")).append("\"");
            first = false;
        }
        sb.append("]");
        return sb.toString();
    }
}
