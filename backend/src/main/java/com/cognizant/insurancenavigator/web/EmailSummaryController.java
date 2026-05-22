package com.cognizant.insurancenavigator.web;

import com.cognizant.insurancenavigator.config.CookieConfig;
import com.cognizant.insurancenavigator.dto.CoverageDetermination;
import com.cognizant.insurancenavigator.dto.EmailSummaryPreview;
import com.cognizant.insurancenavigator.dto.ErrorResponse;
import com.cognizant.insurancenavigator.dto.PlanRecommendation;
import com.cognizant.insurancenavigator.dto.PlanRecommendations;
import com.cognizant.insurancenavigator.dto.PolicySummaryCard;
import com.cognizant.insurancenavigator.dto.RenewalAlertCard;
import com.cognizant.insurancenavigator.orchestrator.Intent;
import com.cognizant.insurancenavigator.session.QnATurn;
import com.cognizant.insurancenavigator.session.SessionState;
import com.cognizant.insurancenavigator.session.SessionStore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/email-summary")
@RequiredArgsConstructor
public class EmailSummaryController {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final SessionStore sessionStore;
    private final CookieConfig cookieConfig;

    public record PreviewRequest(String recipientEmail) {}

    @PostMapping("/preview")
    public ResponseEntity<?> preview(@RequestBody PreviewRequest body, HttpServletRequest request) {
        String sessionId = cookieConfig.readSessionId(request);
        Optional<SessionState> sessionOpt = sessionStore.get(sessionId);
        if (sessionOpt.isEmpty()) {
            return ResponseEntity.status(401).body(new ErrorResponse("Session required.", "UNAUTHORIZED", UUID.randomUUID().toString()));
        }
        if (body == null || body.recipientEmail() == null || !EMAIL.matcher(body.recipientEmail()).matches()) {
            return ResponseEntity.badRequest().body(new ErrorResponse("Invalid email address.", "BAD_REQUEST", UUID.randomUUID().toString()));
        }
        SessionState session = sessionOpt.get();
        if (session.getPolicy() == null && session.getQnaHistory().isEmpty()) {
            return ResponseEntity.status(409).body(new ErrorResponse(
                    "Nothing to summarise yet. Look up a policy or run a recommendation first.",
                    "EMPTY_SESSION", UUID.randomUUID().toString()));
        }

        String html = renderHtml(session);
        String plain = renderPlainText(session);
        return ResponseEntity.ok(new EmailSummaryPreview(html, plain, body.recipientEmail(), true,
                "Preview only — no email was sent."));
    }

    private String renderHtml(SessionState session) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><html><head><meta charset=\"utf-8\"><title>Session summary</title></head>");
        sb.append("<body style=\"font-family: -apple-system, Segoe UI, sans-serif; color:#4A453E; background:#FBF7EE; padding:24px;\">");
        sb.append("<h1 style=\"font-family: 'Plus Jakarta Sans', sans-serif; color:#1F5F54; margin:0 0 16px;\">Insurance Navigator — Session summary</h1>");
        sb.append("<p style=\"color:#7A7268; margin:0 0 24px;\">Informational only. Verify with your insurer before treatment decisions.</p>");

        PolicySummaryCard policy = session.getPolicy();
        if (policy != null) {
            sb.append(htmlPolicySection(policy));
        }

        List<QnATurn> qa = session.getQnaHistory();
        if (!qa.isEmpty()) {
            sb.append("<h2 style=\"color:#1F5F54;\">Coverage Q&amp;A</h2>");
            for (QnATurn t : qa) {
                if (t.intent() == Intent.COVERAGE_QNA && t.structuredCard() instanceof CoverageDetermination cd) {
                    sb.append(htmlCoverageSection(cd, escape(t.userMessage())));
                }
            }
        }

        for (QnATurn t : qa) {
            if (t.intent() == Intent.RENEWAL && t.structuredCard() instanceof RenewalAlertCard rc) {
                sb.append(htmlRenewalSection(rc));
                break;
            }
        }

        for (QnATurn t : qa) {
            if (t.intent() == Intent.RECOMMEND && t.structuredCard() instanceof PlanRecommendations recs) {
                sb.append(htmlRecommendationsSection(recs));
                break;
            }
        }

        sb.append("<p style=\"color:#7A7268; margin-top:32px; font-size:12px;\">PHI-safe session — no personal data is logged or persisted server-side.</p>");
        sb.append("</body></html>");
        return sb.toString();
    }

    private String htmlPolicySection(PolicySummaryCard p) {
        StringBuilder sb = new StringBuilder();
        sb.append("<h2 style=\"color:#1F5F54;\">Your policy</h2>");
        sb.append("<table style=\"border-collapse:collapse; width:100%; background:#F4ECDB; border-radius:12px; padding:16px;\">");
        sb.append(htmlRow("Plan", escape(p.planName())));
        sb.append(htmlRow("Insurer", escape(p.insurer())));
        sb.append(htmlRow("Status", escape(p.status().name())));
        sb.append(htmlRow("Sum insured", escape(p.sumInsuredFormatted())));
        sb.append(htmlRow("Premium", escape(p.premiumFormatted())));
        sb.append(htmlRow("Validity", escape(p.validityStart().toString()) + " &rarr; " + escape(p.validityEnd().toString())));
        sb.append(htmlRow("Network", p.networkHospitalsCount() + "+ cashless hospitals"));
        sb.append(htmlRow("Member ID", escape(p.memberIdMasked())));
        sb.append("</table>");
        return sb.toString();
    }

    private String htmlCoverageSection(CoverageDetermination cd, String question) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div style=\"background:#F4ECDB; border-radius:12px; padding:16px; margin:12px 0;\">");
        if (question != null && !question.isBlank()) {
            sb.append("<p style=\"margin:0 0 8px; color:#7A7268;\">You asked: ").append(escape(question)).append("</p>");
        }
        String badge = cd.covered() ? "Covered" : "Not Covered";
        String badgeColor = cd.covered() ? "#2F7558" : "#B85844";
        sb.append("<p style=\"margin:0 0 8px;\"><strong style=\"color:").append(badgeColor).append(";\">")
                .append(badge).append("</strong> — ").append(escape(cd.treatment())).append("</p>");
        sb.append("<table style=\"border-collapse:collapse; width:100%;\">");
        sb.append(htmlRow("Sub-limit", escape(cd.subLimitFormatted())));
        sb.append(htmlRow("Pre-authorisation", cd.preAuthRequired()
                ? ("Required, " + cd.preAuthLeadHours() + "h lead time")
                : "Not required"));
        sb.append(htmlRow("Waiting period", cd.waitingPeriodMonths() == 0
                ? "None"
                : cd.waitingPeriodMonths() + " months (" + (cd.waitingPeriodCleared() ? "cleared" : "pending") + ")"));
        sb.append(htmlRow("Network only", cd.networkOnly() ? "Yes" : "No"));
        sb.append("</table>");
        sb.append("</div>");
        return sb.toString();
    }

    private String htmlRenewalSection(RenewalAlertCard rc) {
        StringBuilder sb = new StringBuilder();
        sb.append("<h2 style=\"color:#1F5F54;\">Renewal guidance (").append(escape(rc.urgency())).append(")</h2>");
        sb.append("<div style=\"background:#F4ECDB; border-left:4px solid #D89A3F; border-radius:8px; padding:16px;\">");
        if (rc.daysSinceExpiry() != null) {
            sb.append("<p style=\"margin:0 0 12px;\"><strong>Policy lapsed ").append(rc.daysSinceExpiry()).append(" days ago.</strong></p>");
        } else if (rc.daysToExpiry() != null) {
            sb.append("<p style=\"margin:0 0 12px;\"><strong>Policy expires in ").append(rc.daysToExpiry()).append(" days.</strong></p>");
        }
        sb.append("<p style=\"margin:8px 0; color:#7A7268;\">What you'll lose:</p><ul>");
        for (String c : rc.gapConsequences()) sb.append("<li>").append(escape(c)).append("</li>");
        sb.append("</ul>");
        sb.append("<p style=\"margin:8px 0; color:#7A7268;\">Renew in 3 steps:</p><ol>");
        for (String s : rc.renewalSteps()) sb.append("<li>").append(escape(s)).append("</li>");
        sb.append("</ol>");
        sb.append("<p style=\"margin:8px 0 0;\">Grace period: ").append(rc.gracePeriodDays()).append(" days &middot; ");
        sb.append("<a href=\"").append(escape(rc.renewalPortalUrl())).append("\">Open renewal portal</a></p>");
        sb.append("</div>");
        return sb.toString();
    }

    private String htmlRecommendationsSection(PlanRecommendations recs) {
        StringBuilder sb = new StringBuilder();
        sb.append("<h2 style=\"color:#1F5F54;\">Top 3 plan recommendations</h2>");
        sb.append("<table style=\"border-collapse:collapse; width:100%;\">");
        for (PlanRecommendation r : recs.plans()) {
            sb.append("<tr><td style=\"background:#F4ECDB; border-radius:12px; padding:16px; margin:8px 0;\">");
            sb.append("<p style=\"margin:0 0 4px;\"><strong>#").append(r.rank()).append(" ")
                    .append(escape(r.insurer())).append(" &mdash; ").append(escape(r.planName())).append("</strong></p>");
            sb.append("<p style=\"margin:0 0 8px;\">").append(escape(r.annualPremiumFormatted()))
                    .append(" premium &middot; ").append(escape(r.sumInsuredFormatted())).append(" cover</p>");
            sb.append("<ul style=\"margin:0 0 8px; padding-left:20px;\">");
            for (String f : r.keyFeatures()) sb.append("<li>").append(escape(f)).append("</li>");
            sb.append("</ul>");
            sb.append("<p style=\"margin:0; font-style:italic; color:#1F5F54;\">").append(escape(r.justification())).append("</p>");
            sb.append("</td></tr><tr><td style=\"height:8px;\"></td></tr>");
        }
        sb.append("</table>");
        return sb.toString();
    }

    private String htmlRow(String label, String value) {
        return "<tr><td style=\"padding:4px 8px; color:#7A7268;\">" + escape(label) + "</td>" +
                "<td style=\"padding:4px 8px;\">" + value + "</td></tr>";
    }

    private String renderPlainText(SessionState session) {
        StringBuilder sb = new StringBuilder();
        sb.append("INSURANCE NAVIGATOR — SESSION SUMMARY\n");
        sb.append("Informational only. Verify with your insurer before treatment decisions.\n\n");

        PolicySummaryCard p = session.getPolicy();
        if (p != null) {
            sb.append("YOUR POLICY\n");
            sb.append("  Plan: ").append(p.planName()).append("\n");
            sb.append("  Insurer: ").append(p.insurer()).append("\n");
            sb.append("  Status: ").append(p.status()).append("\n");
            sb.append("  Sum insured: ").append(p.sumInsuredFormatted()).append("\n");
            sb.append("  Premium: ").append(p.premiumFormatted()).append("\n");
            sb.append("  Validity: ").append(p.validityStart()).append(" -> ").append(p.validityEnd()).append("\n");
            sb.append("  Member ID: ").append(p.memberIdMasked()).append("\n\n");
        }

        for (QnATurn t : session.getQnaHistory()) {
            if (t.intent() == Intent.COVERAGE_QNA && t.structuredCard() instanceof CoverageDetermination cd) {
                sb.append("COVERAGE — ").append(cd.treatment()).append("\n");
                sb.append("  ").append(cd.covered() ? "Covered" : "Not covered").append("\n");
                sb.append("  Sub-limit: ").append(cd.subLimitFormatted()).append("\n");
                sb.append("  Pre-auth: ").append(cd.preAuthRequired() ? "Required, " + cd.preAuthLeadHours() + "h lead" : "Not required").append("\n");
                sb.append("  Waiting period: ").append(cd.waitingPeriodMonths() == 0 ? "None" :
                        cd.waitingPeriodMonths() + " months (" + (cd.waitingPeriodCleared() ? "cleared" : "pending") + ")").append("\n\n");
            }
        }

        for (QnATurn t : session.getQnaHistory()) {
            if (t.intent() == Intent.RENEWAL && t.structuredCard() instanceof RenewalAlertCard rc) {
                sb.append("RENEWAL (").append(rc.urgency()).append(")\n");
                if (rc.daysSinceExpiry() != null) sb.append("  Days since expiry: ").append(rc.daysSinceExpiry()).append("\n");
                if (rc.daysToExpiry() != null) sb.append("  Days to expiry: ").append(rc.daysToExpiry()).append("\n");
                sb.append("  Grace period: ").append(rc.gracePeriodDays()).append(" days\n");
                sb.append("  Renewal portal: ").append(rc.renewalPortalUrl()).append("\n\n");
                break;
            }
        }

        for (QnATurn t : session.getQnaHistory()) {
            if (t.intent() == Intent.RECOMMEND && t.structuredCard() instanceof PlanRecommendations recs) {
                sb.append("TOP 3 PLAN RECOMMENDATIONS\n");
                for (PlanRecommendation r : recs.plans()) {
                    sb.append("  #").append(r.rank()).append(" ").append(r.insurer()).append(" — ").append(r.planName()).append("\n");
                    sb.append("     Premium: ").append(r.annualPremiumFormatted()).append("\n");
                    sb.append("     Cover: ").append(r.sumInsuredFormatted()).append("\n");
                    sb.append("     ").append(r.justification()).append("\n");
                }
                break;
            }
        }

        return sb.toString();
    }

    private String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
