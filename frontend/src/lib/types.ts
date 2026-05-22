// TS mirrors of the backend DTOs in com.cognizant.insurancenavigator.dto.

export type PolicyStatus = 'ACTIVE' | 'NEAR_EXPIRY' | 'EXPIRED' | 'NOT_FOUND';

export interface PolicySummaryCard {
  memberIdMasked: string;
  planName: string;
  insurer: string;
  sumInsuredInr: number;
  sumInsuredFormatted: string;
  validityStart: string;
  validityEnd: string;
  daysToExpiry: number | null;
  daysSinceExpiry: number | null;
  premiumInr: number;
  premiumFormatted: string;
  networkHospitalsCount: number;
  coveredCategories: string[];
  gracePeriodDays: number;
  renewalPortalUrl: string;
  status: PolicyStatus;
}

export interface CoverageDetermination {
  treatment: string;
  covered: boolean;
  subLimitInr: number | null;
  subLimitFormatted: string;
  preAuthRequired: boolean;
  preAuthLeadHours: number | null;
  waitingPeriodMonths: number;
  waitingPeriodCleared: boolean;
  networkOnly: boolean;
  inNetworkNote: string;
  outOfNetworkNote: string;
}

export interface RenewalAlertCard {
  urgency: 'HIGH' | 'MEDIUM';
  daysSinceExpiry: number | null;
  daysToExpiry: number | null;
  gapConsequences: string[];
  renewalSteps: string[];
  gracePeriodDays: number;
  renewalPortalUrl: string;
}

export interface PlanRecommendation {
  rank: number;
  planName: string;
  insurer: string;
  annualPremiumInr: number;
  annualPremiumFormatted: string;
  sumInsuredInr: number;
  sumInsuredFormatted: string;
  keyFeatures: string[];
  justification: string;
}

export interface PlanRecommendations {
  plans: PlanRecommendation[];
}

export interface NotFoundCard {
  message: string;
  supportPhone: string;
  supportEmail: string;
  suggestion: string;
}

export type CardType =
  | 'POLICY_SUMMARY'
  | 'COVERAGE_DETERMINATION'
  | 'RENEWAL_ALERT'
  | 'PLAN_RECOMMENDATIONS'
  | 'NOT_FOUND';

export type CardPayload =
  | { type: 'POLICY_SUMMARY'; payload: PolicySummaryCard }
  | { type: 'COVERAGE_DETERMINATION'; payload: CoverageDetermination }
  | { type: 'RENEWAL_ALERT'; payload: RenewalAlertCard }
  | { type: 'PLAN_RECOMMENDATIONS'; payload: PlanRecommendations }
  | { type: 'NOT_FOUND'; payload: NotFoundCard };

export type Intent =
  | 'LOOKUP'
  | 'COVERAGE_QNA'
  | 'RENEWAL'
  | 'RECOMMEND'
  | 'SMALLTALK';

export type StreamEvent =
  | { kind: 'meta'; intent: Intent; agent: string }
  | { kind: 'text_delta'; text: string }
  | { kind: 'card'; card: CardPayload }
  | { kind: 'quick_replies'; replies: string[] }
  | { kind: 'done' }
  | { kind: 'error'; error: string; code: string };

export interface EmailSummaryPreview {
  html: string;
  plainText: string;
  recipient: string;
  simulated: boolean;
  note: string;
}

export interface SessionStartResponse {
  welcome: string;
  sessionTtlSeconds: number;
}

// UI-side chat message (not from the API). Cards live inline inside a bot message.
export interface ChatMessage {
  id: string;
  role: 'user' | 'bot';
  text: string;
  cards: CardPayload[];
  quickReplies: string[];
  streaming: boolean;
}
