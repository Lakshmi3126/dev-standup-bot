
        package com.example.standupbot.intelligence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Uses deterministic rules when Gemini is unavailable.
 */
public final class FallbackBlockerAnalysisProvider implements BlockerAnalysisProvider {

    private static final Logger log =
            LoggerFactory.getLogger(FallbackBlockerAnalysisProvider.class);

    private final BlockerAnalysisProvider primary;
    private final BlockerAnalysisProvider fallback;

    public FallbackBlockerAnalysisProvider(
            BlockerAnalysisProvider primary,
            BlockerAnalysisProvider fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public String name() {
        return primary.name() + " (with heuristic fallback)";
    }

    @Override
    public Analysis analyze(String description) {
        try {
            return primary.analyze(description);
        } catch (GeminiFallbackException e) {
            log.error("GEMINI FAILURE: {}", e.getMessage(), e);
            log.warn("Switching to heuristic fallback.");
            return fallback.analyze(description);
        }
    }
}
