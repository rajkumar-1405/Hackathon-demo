package com.cognizant.insurancenavigator.dto;

/**
 * One SSE event emitted by an agent. Matches the event types in api.md.
 *
 * Use the static factory methods to build:
 *   AgentEvent.meta(intent, agent)
 *   AgentEvent.textDelta(text)
 *   AgentEvent.card(type, payload)
 *   AgentEvent.quickReplies(list)
 *   AgentEvent.done()
 *   AgentEvent.error(message, code)
 */
public record AgentEvent(String name, Object data) {

    public static AgentEvent meta(String intent, String agent) {
        return new AgentEvent("meta", new Meta(intent, agent));
    }

    public static AgentEvent textDelta(String text) {
        return new AgentEvent("text_delta", new TextDelta(text));
    }

    public static AgentEvent card(String type, Object payload) {
        return new AgentEvent("card", new Card(type, payload));
    }

    public static AgentEvent quickReplies(java.util.List<String> replies) {
        return new AgentEvent("quick_replies", new QuickReplies(replies));
    }

    public static AgentEvent done() {
        return new AgentEvent("done", new Done(true));
    }

    public static AgentEvent error(String error, String code) {
        return new AgentEvent("error", new ErrorPayload(error, code));
    }

    public record Meta(String intent, String agent) {}
    public record TextDelta(String text) {}
    public record Card(String type, Object payload) {}
    public record QuickReplies(java.util.List<String> replies) {}
    public record Done(boolean endTurn) {}
    public record ErrorPayload(String error, String code) {}
}
