package com.example.standupbot.intelligence;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.time.Duration;

@ConfigurationProperties(prefix = "gemini")
public record GeminiApiProperties(String apiKey, String model,
        Duration connectTimeout, Duration readTimeout) {
    public GeminiApiProperties {
        model = model == null || model.isBlank() ? "gemini-3.8-flash" : model.trim();
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(5) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(30) : readTimeout;
        if (connectTimeout.isZero() || connectTimeout.isNegative() || readTimeout.isZero() || readTimeout.isNegative()) {
            throw new IllegalArgumentException("Gemini timeouts must be positive");
        }
    }
    public boolean isConfigured() { return apiKey != null && !apiKey.isBlank(); }
}
