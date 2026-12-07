package com.example.standupbot.intelligence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Uses deterministic rules only when a configured Gemini request is transiently unavailable/invalid. */
public final class FallbackBlockerAnalysisProvider implements BlockerAnalysisProvider {
    private static final Logger log = LoggerFactory.getLogger(FallbackBlockerAnalysisProvider.class);
    private final BlockerAnalysisProvider primary;
    private final BlockerAnalysisProvider fallback;

    public FallbackBlockerAnalysisProvider(BlockerAnalysisProvider primary, BlockerAnalysisProvider fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override public String name() { return primary.name() + " (with heuristic fallback)"; }

    @Override public Analysis analyze(String description) {
        try {
            return primary.analyze(description);
        } catch (GeminiFallbackException e) {
            log.warn("Gemini analysis failed; using explicit heuristic fallback: {}", e.getMessage());
            return fallback.analyze(description);
        }
    }
}
