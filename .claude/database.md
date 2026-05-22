# Database & Data Model

Two layers of state:

1. **H2 in-memory tables** — seeded from JSON at startup. Hold the *insurer-side* data (the policies the bot knows about and the plan catalogue). Read-only after seeding.
2. **In-process session map** — `ConcurrentHashMap<String, SessionState>`. Holds the *user-side* data (which policy the current user looked up, their Q&A history, their profiling answers). Wiped on TTL or browser-close.

Nothing is persisted to disk. The H2 instance uses `jdbc:h2:mem:inb;DB_CLOSE_DELAY=-1` and dies with the JVM.

---

## H2 schema

### Table: `POLICY`

Represents one insurance policy that a Member ID could resolve to. The seed file `data/policies.json` populates this on startup.

| Column | Type | Notes |
|---|---|---|
| `MEMBER_ID` | VARCHAR(32) PRIMARY KEY | The lookup key. Format: `MID-{TAG}-{NNN}`. |
| `PLAN_NAME` | VARCHAR(128) NOT NULL | e.g. "Optima Secure". |
| `INSURER` | VARCHAR(64) NOT NULL | e.g. "HDFC Ergo". |
| `SUM_INSURED_INR` | BIGINT NOT NULL | Stored as paise-free integer rupees. |
| `VALIDITY_START` | DATE NOT NULL | Inclusive. |
| `VALIDITY_END` | DATE NOT NULL | Inclusive. Used to compute Active/Near-expiry/Expired. |
| `PREMIUM_INR` | BIGINT NOT NULL | Annual premium. |
| `NETWORK_HOSPITALS_COUNT` | INT NOT NULL | Headline cashless-network size. |
| `COVERED_CATEGORIES_JSON` | VARCHAR(512) NOT NULL | JSON array of category strings. |
| `GRACE_PERIOD_DAYS` | INT NOT NULL | For renewal logic. Typically 30. |
| `RENEWAL_PORTAL_URL` | VARCHAR(256) NOT NULL | Mock URL for the demo. |

#### Computed status (not stored)

```
PolicyStatus.of(validityEnd, today):
  if today >  validityEnd                 → EXPIRED
  if today >= validityEnd - 30 days       → NEAR_EXPIRY
  else                                    → ACTIVE
```

`NOT_FOUND` is not a row state — it's the absence of a matching row.

### Table: `COVERAGE_ITEM`

One row per treatment per policy. The Coverage Q&A agent reads from here to answer questions like "Is X covered?". A treatment that doesn't appear in this table for a given policy is implicitly **not covered**.

| Column | Type | Notes |
|---|---|---|
| `ID` | BIGINT IDENTITY PRIMARY KEY | Synthetic key. |
| `MEMBER_ID` | VARCHAR(32) NOT NULL | Foreign key to `POLICY.MEMBER_ID`. |
| `TREATMENT` | VARCHAR(128) NOT NULL | Canonical name e.g. "Knee replacement". |
| `TREATMENT_ALIASES_JSON` | VARCHAR(512) | JSON array of synonyms/spellings the agent can match against. |
| `COVERED` | BOOLEAN NOT NULL | If FALSE, the row exists to *explicitly* say not covered (e.g. cosmetic procedures). |
| `SUB_LIMIT_INR` | BIGINT | NULL means "no sub-limit, up to full sum insured". |
| `PRE_AUTH_REQUIRED` | BOOLEAN NOT NULL | |
| `PRE_AUTH_LEAD_HOURS` | INT | NULL when pre-auth not required. Typical: 24, 48. |
| `WAITING_PERIOD_MONTHS` | INT NOT NULL | 0 means immediately covered. |
| `NETWORK_ONLY` | BOOLEAN NOT NULL | If TRUE, only network hospitals covered. |
| `IN_NETWORK_NOTE` | VARCHAR(256) | Plain-language cost implication. |
| `OUT_OF_NETWORK_NOTE` | VARCHAR(256) | Plain-language cost implication. |

Index: `IDX_COVERAGE_MEMBER` on `MEMBER_ID`.

### Table: `PLAN`

The catalogue of plans the recommender can suggest. Populated from `data/plans.json`.

| Column | Type | Notes |
|---|---|---|
| `ID` | BIGINT IDENTITY PRIMARY KEY | |
| `PLAN_NAME` | VARCHAR(128) NOT NULL | |
| `INSURER` | VARCHAR(64) NOT NULL | One of the seeded Indian insurer brands. |
| `ANNUAL_PREMIUM_INR` | BIGINT NOT NULL | |
| `SUM_INSURED_INR` | BIGINT NOT NULL | |
| `FAMILY_FLOATER` | BOOLEAN NOT NULL | |
| `MIN_FAMILY_SIZE` | INT NOT NULL | Suitability lower bound. |
| `MAX_FAMILY_SIZE` | INT NOT NULL | Suitability upper bound. |
| `MIN_INCOME_BRACKET` | VARCHAR(16) NOT NULL | One of: `UNDER_5L`, `5L_10L`, `10L_25L`, `25L_PLUS`. |
| `STRONG_FOR_JSON` | VARCHAR(256) NOT NULL | JSON array of conditions this plan is strong for (e.g. `["maternity","cardiac"]`). |
| `KEY_FEATURES_JSON` | VARCHAR(1024) NOT NULL | JSON array of feature strings. |
| `WAITING_PERIOD_SUMMARY` | VARCHAR(256) NOT NULL | Plain-language summary. |

---

## Seed data

### `data/policies.json` — 3 policies

```json
[
  {
    "memberId": "MID-ACTIVE-001",
    "planName": "Optima Secure",
    "insurer": "HDFC Ergo",
    "sumInsuredInr": 500000,
    "validityStart": "2025-04-01",
    "validityEnd": "2026-03-31",
    "premiumInr": 14500,
    "networkHospitalsCount": 10000,
    "coveredCategories": ["Hospitalisation","Day-care","Ambulance","Maternity"],
    "gracePeriodDays": 30,
    "renewalPortalUrl": "https://portal.hdfcergo.com/renew",
    "coverage": [
      { "treatment": "Knee replacement",      "aliases": ["TKR","knee surgery"], "covered": true, "subLimitInr": 250000, "preAuthRequired": true, "preAuthLeadHours": 48, "waitingPeriodMonths": 24, "networkOnly": false, "inNetworkNote": "Cashless at network hospitals.", "outOfNetworkNote": "Reimbursement after discharge." },
      { "treatment": "Cataract surgery",      "aliases": ["cataract"],            "covered": true, "subLimitInr": 40000,  "preAuthRequired": true, "preAuthLeadHours": 24, "waitingPeriodMonths": 24, "networkOnly": false, "inNetworkNote": "Cashless if pre-authorised.", "outOfNetworkNote": "Submit claim within 30 days." },
      { "treatment": "Maternity (normal)",    "aliases": ["delivery"],            "covered": true, "subLimitInr": 50000,  "preAuthRequired": true, "preAuthLeadHours": 48, "waitingPeriodMonths": 36, "networkOnly": true,  "inNetworkNote": "Network only.",                  "outOfNetworkNote": "Out-of-network maternity not reimbursed." },
      { "treatment": "ICU stay",              "aliases": ["intensive care"],      "covered": true, "subLimitInr": null,   "preAuthRequired": true, "preAuthLeadHours": 24, "waitingPeriodMonths": 0,  "networkOnly": false, "inNetworkNote": "Up to full sum insured.",       "outOfNetworkNote": "Reimbursement at network rates." },
      { "treatment": "Dental",                "aliases": ["dental treatment"],    "covered": false }
    ]
  },
  {
    "memberId": "MID-NEAR-002",
    "planName": "Family Health Optima",
    "insurer": "Star Health",
    "sumInsuredInr": 750000,
    "validityStart": "2025-06-15",
    "validityEnd": "<NEAR_EXPIRY_DATE>",
    "premiumInr": 18900,
    "networkHospitalsCount": 14000,
    "coveredCategories": ["Hospitalisation","Day-care","Ambulance","Pre/Post hospitalisation"],
    "gracePeriodDays": 30,
    "renewalPortalUrl": "https://www.starhealth.in/renew",
    "coverage": [
      { "treatment": "Cardiac bypass",        "aliases": ["CABG","heart bypass"], "covered": true, "subLimitInr": 400000, "preAuthRequired": true, "preAuthLeadHours": 48, "waitingPeriodMonths": 24, "networkOnly": false, "inNetworkNote": "Cashless at network.",            "outOfNetworkNote": "Reimbursement within policy limit." },
      { "treatment": "Hospitalisation",       "aliases": ["admission"],           "covered": true, "subLimitInr": null,   "preAuthRequired": true, "preAuthLeadHours": 24, "waitingPeriodMonths": 0,  "networkOnly": false, "inNetworkNote": "Cashless preferred.",             "outOfNetworkNote": "Reimbursement after discharge." },
      { "treatment": "Ambulance",             "aliases": [],                      "covered": true, "subLimitInr": 2500,   "preAuthRequired": false,"preAuthLeadHours": null,"waitingPeriodMonths": 0,  "networkOnly": false, "inNetworkNote": "Direct billing at network.",       "outOfNetworkNote": "Reimbursement against receipt." }
    ]
  },
  {
    "memberId": "MID-EXPIRED-003",
    "planName": "ReAssure",
    "insurer": "Niva Bupa",
    "sumInsuredInr": 1000000,
    "validityStart": "2024-02-01",
    "validityEnd": "<EXPIRED_DATE>",
    "premiumInr": 21000,
    "networkHospitalsCount": 9500,
    "coveredCategories": ["Hospitalisation","Day-care","Restored sum insured","Senior-care"],
    "gracePeriodDays": 30,
    "renewalPortalUrl": "https://www.nivabupa.com/renew",
    "coverage": [
      { "treatment": "Diabetes management",   "aliases": ["diabetes"],            "covered": true, "subLimitInr": 100000, "preAuthRequired": false,"preAuthLeadHours": null,"waitingPeriodMonths": 36, "networkOnly": false, "inNetworkNote": "OPD covered.",                    "outOfNetworkNote": "Reimbursement post-claim." }
    ]
  }
]
```

`<NEAR_EXPIRY_DATE>` and `<EXPIRED_DATE>` are placeholders that `DataSeedConfig` substitutes at startup with `today + 14 days` and `today - 21 days` respectively, so the demo always shows realistic urgency without manually editing the JSON before each run.

### `data/plans.json` — 8 plans

```json
[
  { "planName": "Optima Secure",            "insurer": "HDFC Ergo",      "annualPremiumInr": 14500, "sumInsuredInr": 500000,  "familyFloater": false, "minFamilySize": 1, "maxFamilySize": 2, "minIncomeBracket": "UNDER_5L", "strongFor": ["general"],                  "keyFeatures": ["No room-rent cap","Restoration benefit","10,000+ network hospitals"],          "waitingPeriodSummary": "PED 36 months, specific 24 months" },
  { "planName": "Family Health Optima",     "insurer": "Star Health",    "annualPremiumInr": 18900, "sumInsuredInr": 750000,  "familyFloater": true,  "minFamilySize": 2, "maxFamilySize": 4, "minIncomeBracket": "5L_10L",   "strongFor": ["family","cardiac"],         "keyFeatures": ["Floater across family","Pre/post hospitalisation 60/90 days"],                 "waitingPeriodSummary": "PED 36 months" },
  { "planName": "ReAssure",                 "insurer": "Niva Bupa",      "annualPremiumInr": 21000, "sumInsuredInr": 1000000, "familyFloater": true,  "minFamilySize": 2, "maxFamilySize": 6, "minIncomeBracket": "10L_25L",  "strongFor": ["senior-care","diabetes"],   "keyFeatures": ["Restore-on-exhaustion","Lock the price","OPD add-on"],                          "waitingPeriodSummary": "PED 24 months" },
  { "planName": "Care Advantage",           "insurer": "Care Health",    "annualPremiumInr": 16500, "sumInsuredInr": 500000,  "familyFloater": true,  "minFamilySize": 2, "maxFamilySize": 4, "minIncomeBracket": "UNDER_5L", "strongFor": ["maternity"],                "keyFeatures": ["Maternity after 24 months","Newborn cover from day 1"],                         "waitingPeriodSummary": "Maternity 24 months" },
  { "planName": "Complete Health",          "insurer": "ICICI Lombard",  "annualPremiumInr": 19800, "sumInsuredInr": 750000,  "familyFloater": true,  "minFamilySize": 1, "maxFamilySize": 5, "minIncomeBracket": "5L_10L",   "strongFor": ["general","family"],         "keyFeatures": ["Cashless at 7,000+ hospitals","Health check-up included"],                      "waitingPeriodSummary": "PED 36 months" },
  { "planName": "MediCare Plus",            "insurer": "Tata AIG",       "annualPremiumInr": 24500, "sumInsuredInr": 1500000, "familyFloater": true,  "minFamilySize": 2, "maxFamilySize": 6, "minIncomeBracket": "10L_25L",  "strongFor": ["cardiac","critical-illness"],"keyFeatures": ["Critical illness rider","No co-pay below age 60"],                              "waitingPeriodSummary": "PED 24 months" },
  { "planName": "Senior Citizen Red Carpet","insurer": "Star Health",    "annualPremiumInr": 28000, "sumInsuredInr": 500000,  "familyFloater": false, "minFamilySize": 1, "maxFamilySize": 2, "minIncomeBracket": "5L_10L",   "strongFor": ["senior-care","diabetes"],   "keyFeatures": ["Entry age 60-75","Pre-existing covered from year 2"],                            "waitingPeriodSummary": "PED 12 months" },
  { "planName": "Optima Restore",           "insurer": "HDFC Ergo",      "annualPremiumInr": 32000, "sumInsuredInr": 2000000, "familyFloater": true,  "minFamilySize": 2, "maxFamilySize": 6, "minIncomeBracket": "25L_PLUS", "strongFor": ["family","maternity"],       "keyFeatures": ["Restore benefit unlimited","Maternity + IVF cover","Worldwide emergency cover"],"waitingPeriodSummary": "PED 24 months" }
]
```

---

## Java entities

### `Policy.java`

```java
@Entity
@Table(name = "POLICY")
public class Policy {
    @Id
    @Column(name = "MEMBER_ID", length = 32)
    private String memberId;

    private String planName;
    private String insurer;
    private long sumInsuredInr;
    private LocalDate validityStart;
    private LocalDate validityEnd;
    private long premiumInr;
    private int networkHospitalsCount;

    @Column(columnDefinition = "VARCHAR(512)")
    private String coveredCategoriesJson;

    private int gracePeriodDays;
    private String renewalPortalUrl;

    @OneToMany(mappedBy = "memberId", fetch = FetchType.EAGER)
    private List<CoverageItem> coverageItems;

    // computed, not persisted
    @Transient
    public PolicyStatus statusAsOf(LocalDate today) { /* ... */ }
}
```

### `CoverageItem.java`

```java
@Entity
@Table(name = "COVERAGE_ITEM", indexes = @Index(name = "IDX_COVERAGE_MEMBER", columnList = "MEMBER_ID"))
public class CoverageItem {
    @Id @GeneratedValue
    private Long id;

    private String memberId;
    private String treatment;
    private String treatmentAliasesJson;
    private boolean covered;
    private Long subLimitInr; // nullable
    private boolean preAuthRequired;
    private Integer preAuthLeadHours; // nullable
    private int waitingPeriodMonths;
    private boolean networkOnly;
    private String inNetworkNote;
    private String outOfNetworkNote;
}
```

### `Plan.java`

```java
@Entity
@Table(name = "PLAN")
public class Plan {
    @Id @GeneratedValue
    private Long id;

    private String planName;
    private String insurer;
    private long annualPremiumInr;
    private long sumInsuredInr;
    private boolean familyFloater;
    private int minFamilySize;
    private int maxFamilySize;
    private String minIncomeBracket; // enum-as-string
    private String strongForJson;
    private String keyFeaturesJson;
    private String waitingPeriodSummary;
}
```

### `PolicyStatus.java`

```java
public enum PolicyStatus { ACTIVE, NEAR_EXPIRY, EXPIRED, NOT_FOUND }
```

---

## Session model (in-memory only — NEVER persisted)

### `SessionState.java`

```java
public final class SessionState {
    // identifiers — never logged
    private final String sessionId;          // opaque UUID, value of INB-SESSION cookie

    // looked-up policy snapshot (null until lookup succeeds)
    @PhiAware private PolicySummaryCard policy;
    @PhiAware private String memberIdInternal; // kept only to re-query coverage; never returned to client unmasked

    // conversation context for the Coverage Q&A agent
    private final List<QnATurn> qnaHistory = new ArrayList<>();

    // profiling answers being collected by the recommender
    private final Map<ProfilingQuestion, String> profilingAnswers = new EnumMap<>(ProfilingQuestion.class);

    // timestamps for TTL eviction
    private final Instant createdAt;
    private volatile Instant lastAccessedAt;
}

public record QnATurn(
    Instant at,
    String userMessage,        // raw text — kept in-session so the next turn has context; scrubbed from logs
    String agentSummaryText,   // plain text the agent emitted
    Object structuredCard,     // POLICY_SUMMARY | COVERAGE_DETERMINATION | RENEWAL_ALERT | PLAN_RECOMMENDATIONS | NOT_FOUND | null
    Intent intent
) {}

public enum ProfilingQuestion { FAMILY_SIZE, INCOME_BRACKET, HEALTH_CONCERN }
```

### `SessionStore.java`

```java
@Component
public class SessionStore {
    private final Map<String, SessionState> sessions = new ConcurrentHashMap<>();
    private static final Duration TTL = Duration.ofMinutes(30);

    public SessionState create() { ... }
    public Optional<SessionState> get(String sessionId) { ... }   // touches lastAccessedAt
    public void end(String sessionId) { sessions.remove(sessionId); }

    @Scheduled(fixedDelay = 5 * 60 * 1000)
    void sweep() { /* evict entries older than TTL */ }
}
```

---

## Data flow in one paragraph

When a user submits `MID-ACTIVE-001` to `/api/chat/stream`, the classifier returns `LOOKUP`, the `LookupAgent` is invoked. The agent calls `PolicyRepository.findById("MID-ACTIVE-001")`, computes `PolicyStatus.ACTIVE` against today's date, builds a `PolicySummaryCard` DTO, and stores it on the user's `SessionState.policy`. Subsequent Q&A turns read `session.policy` and the `CoverageItem` list, format INR amounts via `InrFormatter`, and emit `COVERAGE_DETERMINATION` cards. When the user ends the session (TTL or explicit end), the `SessionState` entry is removed from the map — no policy or PHI survives. The H2 data is unchanged across sessions; the JVM's death is the only point at which it is reset.
