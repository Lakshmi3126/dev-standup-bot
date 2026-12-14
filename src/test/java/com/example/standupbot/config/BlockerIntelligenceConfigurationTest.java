package com.example.standupbot.config;

import com.example.standupbot.intelligence.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class BlockerIntelligenceConfigurationTest {
    private final BlockerIntelligenceConfiguration configuration = new BlockerIntelligenceConfiguration();

    @Test void absentKeySelectsExplicitHeuristicProvider() {
        var selected = configuration.blockerAnalysisProvider(
                new GeminiApiProperties("", "gemini-3.8-flash", Duration.ofSeconds(2), Duration.ofSeconds(20)), new ObjectMapper());
        assertInstanceOf(HeuristicBlockerAnalysisProvider.class, selected);
        assertEquals("heuristic-fallback", selected.name());
    }

    @Test void configuredKeySelectsGeminiWithHeuristicFallback() {
        var selected = configuration.blockerAnalysisProvider(
                new GeminiApiProperties("present", "gemini-3.8-flash", Duration.ofSeconds(2), Duration.ofSeconds(20)), new ObjectMapper());
        assertInstanceOf(FallbackBlockerAnalysisProvider.class, selected);
        assertTrue(selected.name().contains("gemini:gemini-3.8-flash"));
    }
}
