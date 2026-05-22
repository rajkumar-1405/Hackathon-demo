package com.cognizant.insurancenavigator.safety;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.filter.Filter;
import ch.qos.logback.core.spi.FilterReply;

import java.util.regex.Pattern;

/**
 * Defensive belt-and-braces against accidental PHI leakage in logs (rules 1.1, 1.2).
 * Drops log records whose message matches a Member ID pattern. Agent and controller
 * code must still avoid passing PHI to loggers in the first place — this is a safety net,
 * not a substitute.
 */
public class PhiScrubbingFilter extends Filter<ILoggingEvent> {

    private static final Pattern MEMBER_ID_PATTERN = Pattern.compile("MID-[A-Z]+-\\d+", Pattern.CASE_INSENSITIVE);

    @Override
    public FilterReply decide(ILoggingEvent event) {
        String message = event.getFormattedMessage();
        if (message != null && MEMBER_ID_PATTERN.matcher(message).find()) {
            return FilterReply.DENY;
        }
        return FilterReply.NEUTRAL;
    }
}
