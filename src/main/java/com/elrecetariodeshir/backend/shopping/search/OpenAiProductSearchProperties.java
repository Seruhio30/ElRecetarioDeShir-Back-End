package com.elrecetariodeshir.backend.shopping.search;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.shopping.openai")
public record OpenAiProductSearchProperties(
        boolean enabled,
        String apiKey,
        String model,
        int maxToolCalls,
        int maxOutputTokens,
        int timeoutSeconds) {

    public OpenAiProductSearchProperties {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("OpenAI model is required.");
        }

        if (maxToolCalls < 1 || maxToolCalls > 5) {
            throw new IllegalArgumentException(
                    "Search tool call limit must be between 1 and 5.");
        }

        if (maxOutputTokens < 100 || maxOutputTokens > 5000) {
            throw new IllegalArgumentException(
                    "Invalid OpenAI output token limit.");
        }

        if (timeoutSeconds < 5 || timeoutSeconds > 120) {
            throw new IllegalArgumentException(
                    "Invalid OpenAI request timeout.");
        }

        if (enabled && (apiKey == null || apiKey.isBlank())) {
            throw new IllegalArgumentException(
                    "OpenAI API key is required when product search is enabled.");
        }
    }

    @Override
    public String toString() {
        return "OpenAiProductSearchProperties[enabled=" + enabled
                + ", apiKey=REDACTED"
                + ", model=" + model
                + ", maxToolCalls=" + maxToolCalls
                + ", maxOutputTokens=" + maxOutputTokens
                + ", timeoutSeconds=" + timeoutSeconds + "]";
    }
}
