package com.cognizant.insurancenavigator.agents;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads agent system prompts from the classpath at startup (rule 3.4).
 * Prompts live under src/main/resources/agents/prompts/ so that the build packages
 * them as classpath resources without extra Maven configuration.
 */
@Component
public class PromptLoader {

    private final Map<String, String> cache = new ConcurrentHashMap<>();

    @PostConstruct
    public void warmCache() {
        load("system-base");
        load("lookup-agent");
        load("classifier");
        load("coverage-qna-agent");
        load("renewal-agent");
        load("recommender-agent");
    }

    public String load(String name) {
        return cache.computeIfAbsent(name, this::loadFromClasspath);
    }

    private String loadFromClasspath(String name) {
        String path = "agents/prompts/" + name + ".md";
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return new String(in.readAllBytes());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load prompt: " + path, e);
        }
    }
}
