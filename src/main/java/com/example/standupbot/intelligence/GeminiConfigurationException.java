package com.example.standupbot.intelligence;

/** Authentication, invalid model, or invalid request configuration should be fixed, not hidden by fallback. */
public class GeminiConfigurationException extends RuntimeException {
    public GeminiConfigurationException(String message) { super(message); }
    public GeminiConfigurationException(String message, Throwable cause) { super(message, cause); }
}
