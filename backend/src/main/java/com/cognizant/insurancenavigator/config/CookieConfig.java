package com.cognizant.insurancenavigator.config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Builds and reads the INB-SESSION cookie. HttpOnly, SameSite=Lax, Path=/api (rule 4.3).
 */
@Component
public class CookieConfig {

    private final String cookieName;
    private final int maxAgeSeconds;

    public CookieConfig(
            @Value("${inb.session.cookie-name:INB-SESSION}") String cookieName,
            @Value("${inb.session.ttl-minutes:30}") int ttlMinutes) {
        this.cookieName = cookieName;
        this.maxAgeSeconds = (int) Duration.ofMinutes(ttlMinutes).getSeconds();
    }

    public String cookieName() {
        return cookieName;
    }

    public void setSessionCookie(HttpServletResponse response, String sessionId) {
        String header = String.format(
                "%s=%s; Path=/api; Max-Age=%d; HttpOnly; SameSite=Lax",
                cookieName, sessionId, maxAgeSeconds);
        response.addHeader("Set-Cookie", header);
    }

    public void clearSessionCookie(HttpServletResponse response) {
        String header = String.format(
                "%s=; Path=/api; Max-Age=0; HttpOnly; SameSite=Lax",
                cookieName);
        response.addHeader("Set-Cookie", header);
    }

    public String readSessionId(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (cookieName.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}
