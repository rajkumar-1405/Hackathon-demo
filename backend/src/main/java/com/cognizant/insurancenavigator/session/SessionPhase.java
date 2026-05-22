package com.cognizant.insurancenavigator.session;

/**
 * Conversation phase. Used by the Orchestrator to bypass the classifier when the
 * recommender is mid-flow so user answers ("self+spouse", "5L-10L", "diabetes")
 * aren't misrouted to other agents (M3 risk mitigation in milestones.md).
 */
public enum SessionPhase {
    IDLE,
    RECOMMENDING
}
