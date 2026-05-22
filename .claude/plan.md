# Plan — Insurance Navigator Bot

## Overview

The Insurance Navigator Bot is a browser-based conversational AI that translates Indian health-insurance policy documents into plain language. A patient enters their Member ID and the bot returns a structured policy summary card, answers follow-up questions about specific treatments while keeping the policy in context across the conversation, alerts on expired or near-expiry policies with concrete renewal steps, and offers personalised plan recommendations through a brief three-question profiling flow. All amounts are in Indian Rupees with native lakhs/crores grouping. Member ID and personal data are treated as Protected Health Information (PHI) and never logged or persisted.

## Problem statement

Health-insurance penetration in India is below 40% of the population and policy documents are written in complex legal and medical terminology that the average policyholder cannot navigate. Patients routinely delay or avoid care because they cannot confirm what their policy covers, what out-of-pocket costs they face, or whether their hospital is in-network. This causes delayed presentations for serious conditions, financial catastrophe from unanticipated out-of-pocket costs, and significant administrative burden on hospital admission desks fielding policy queries from confused patients. A browser tool that explains policy coverage in plain language — no app download, no insurance industry expertise, no call-centre queue — directly reduces the friction between a patient's healthcare need and their willingness to seek care.

## Goals

### Primary goal
Demonstrate, in a single browser session, that an AI bot can replace the experience of phoning an insurer's helpdesk with a faster, clearer, PHI-safe conversation.

### Secondary goals
- Show that policy literacy and plan recommendation can be delivered through the same interface.
- Make the PHI-safe story visible to the judges (badge, footer disclaimer, no logging).
- Use real Indian insurer brand names so the demo feels authentic to the target market.

### Non-goals (out of scope for PoC)
- Real insurer API integrations.
- Authentication, login, user accounts.
- Persistent storage of any user data.
- Actual email delivery (we simulate with a preview modal).
- Mobile native apps.
- Multi-language support (English only for the PoC).
- Hospital-network lookup beyond what is encoded per-plan.
- Claims filing, document upload, OCR.

## Features

### Must-have (demo fails without these)

#### F1. Member ID Lookup with three-state handling
Patient enters a Member ID. The Lookup Agent returns one of:
- **Active** — full policy summary card in INR.
- **Expired** — triggers the Renewal Advisor with elapsed-since-expiry urgency.
- **Not-Found** — friendly message with support contact and offer to use the Plan Recommender instead.

#### F2. Policy Summary Card
Rich card rendered inline in the chat for Active policies. Fields: plan name, insurer, sum insured in INR, validity start and end dates, premium amount, network indicator (cashless network size), and key covered categories (hospitalisation, day-care procedures, ambulance, maternity).

#### F3. Multi-turn Coverage Q&A with retained context
Patient asks natural questions like "Is my knee replacement covered?" followed by "What is the sub-limit for that?" without restating context. The Coverage Q&A Agent reads the looked-up policy from session state and returns, per query:
- Covered / Not Covered badge.
- Sub-limit amount in INR.
- Pre-authorisation requirement (yes/no, with timing).
- Waiting period status (still in waiting period, or cleared).
- In-network vs out-of-network cost implications.

Minimum three follow-up exchanges in a single session must work without context loss.

#### F4. Renewal Advisor
Auto-triggers when the looked-up policy is Expired or within 30 days of expiry. Returns:
- Plain-language explanation of what coverage has been lost or is about to be lost.
- The risk of a coverage gap.
- Step-by-step renewal guidance: grace period (if any), documents required, link to the insurer's renewal portal (mocked URL).
- Urgency tone calibrated to time remaining or elapsed.

#### F5. Plan Recommender
Three-question profiling flow:
1. Family size (self / self+spouse / family of 3-4 / family of 5+).
2. Annual income bracket (under ₹5L / ₹5L–10L / ₹10L–25L / ₹25L+).
3. Primary health concern or pre-existing condition (none / diabetes / cardiac / maternity-planning / senior-care).

Returns the top 3 ranked plans, each with:
- Plan name and insurer.
- Annual premium in INR.
- Key coverage features relevant to the stated concern.
- One-sentence justification tailored to the patient's answers.

### Must-have — non-feature requirements

- **PHI-safe handling** — strict demo-grade. No Member ID or personal data in server logs, browser console, localStorage, or analytics. Session state in-memory only, wiped on TTL (30 min) or explicit end. Visible PHI-safe badge in the header.
- **Indian numbering** — all rupee amounts formatted as ₹5,00,000 (five lakh) using Indian lakhs/crores grouping.
- **Disclaimer footer** — "Informational only. Verify with your insurer before treatment decisions." visible at all times.

### Nice-to-have (build if time allows)

#### N1. Quick-reply suggestion chips
After each agent response, surface 2–3 tappable follow-up prompts (e.g. "What is the sub-limit?", "Is pre-auth required?", "Show plans"). Speeds up the demo and showcases multi-turn intent without typing.

#### N2. Side-by-side plan comparison view
When the Plan Recommender returns 3 plans, render them as a comparison table (premium, sum insured, key features) alongside or in place of stacked cards. Strong visual moment for judges.

### Cut list (sacrifice in this order if running out of time)

1. **Quick-reply chips (N1)** — only feature flagged as cuttable. Drop first.

Items explicitly NOT in the cut list (must ship if at all possible):
- SSE streaming.
- Simulated email summary modal.
- Side-by-side plan comparison view.

If we run out of time after dropping N1, the next concession is to downgrade the comparison view to stacked plan cards — confirm with the user before doing so.

## Demo flow (the script the developer should test against)

1. User lands on the page → sees friendly welcome and a chat composer pre-prompted for Member ID.
2. User enters `MID-EXPIRED-001` → Renewal Advisor responds with calibrated urgency, gap consequences, renewal steps.
3. User enters `MID-NOTFOUND-XYZ` → Not-Found message with support contact, offer to try Plan Recommender.
4. User enters `MID-ACTIVE-001` → Policy summary card renders inline.
5. User asks "Is my knee replacement covered?" → Coverage badge + sub-limit + pre-auth + waiting period.
6. User asks "What's the sub-limit again for ICU?" → Coverage Q&A retains context, answers without re-asking.
7. User asks "What if I go out of network for that?" → Network cost implications stated clearly.
8. User types "Recommend me a plan" → Recommender starts 3-question flow.
9. User answers all three → top-3 plans rendered side-by-side with premiums and justifications.
10. User clicks "Email me a summary" → preview modal opens with rendered HTML summary; "Sent!" toast fires.
11. User closes tab → session wiped from server memory.
