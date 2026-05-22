package com.cognizant.insurancenavigator.config;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AnthropicConfig {

    private static final Logger log = LoggerFactory.getLogger(AnthropicConfig.class);

    @Bean
    public AnthropicClient anthropicClient(@Value("${anthropic.api.key:}") String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("ANTHROPIC_API_KEY is not set. Agents will fall back to hardcoded narration. " +
                    "Set it via:  $env:ANTHROPIC_API_KEY = 'sk-ant-...'");
            return AnthropicOkHttpClient.builder().apiKey("placeholder-no-key-set").build();
        }
        return AnthropicOkHttpClient.builder().apiKey(apiKey).build();
    }
}
