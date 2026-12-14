package com.example.standupbot.intelligence;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiBlockerAnalysisProviderTest {
    private ObjectMapper mapper;
    private MockRestServiceServer server;
    private GeminiBlockerAnalysisProvider provider;

    @BeforeEach void setUp() {
        mapper = new ObjectMapper();
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com");
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new GeminiBlockerAnalysisProvider(
                new GeminiApiProperties("test-key", "gemini-3.8-flash", Duration.ofSeconds(1), Duration.ofSeconds(1)),
                builder.build(), mapper);
    }

    @Test void sendsGenerateContentAndMapsStructuredFields() throws Exception {
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(method(HttpMethod.POST)).andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(content().json("{\"generationConfig\":{\"responseMimeType\":\"application/json\"}}", false))
                .andRespond(withSuccess(envelope(Map.of("category", "DATABASE", "severity", "HIGH",
                        "requiredTechnicalSkills", new String[]{"Java", "PostgreSQL"},
                        "probableRootCauses", new String[]{"DB unavailable"},
                        "troubleshootingSuggestions", new String[]{"Check PostgreSQL"},
                        "possibleSolutions", new String[]{"Start DB"}, "explanation", "Connection refused.")), org.springframework.http.MediaType.APPLICATION_JSON));
        var result = provider.analyze("Cannot connect to PostgreSQL");
        assertEquals("Database", result.category());
        assertEquals("HIGH", result.severity());
        assertEquals("gemini:gemini-3.8-flash", result.providerName());
        assertEquals("PostgreSQL", result.requiredSkills().get(1));
        assertEquals("Start DB", result.solutions().get(0));
        server.verify();
    }

    @Test void rejectsMissingApiKeyAsConfigurationError() {
        var noKey = new GeminiBlockerAnalysisProvider(new GeminiApiProperties(" ", "gemini-3.8-flash", null, null),
                RestClient.create(), mapper);
        assertThrows(GeminiConfigurationException.class, () -> noKey.analyze("DB down"));
    }

    @Test void invalidModelOutputIsEligibleForHeuristicFallback() {
        respond("{\"category\":\"ALIEN\",\"severity\":\"HIGH\",\"requiredTechnicalSkills\":[],\"probableRootCauses\":[\"x\"],\"troubleshootingSuggestions\":[\"x\"],\"possibleSolutions\":[\"x\"],\"explanation\":\"x\"}");
        assertThrows(GeminiFallbackException.class, () -> provider.analyze("DB down"));
    }

    @Test void malformedCandidateIsRejected() {
        server.expect(anything()).andRespond(withSuccess("{}", org.springframework.http.MediaType.APPLICATION_JSON));
        assertThrows(GeminiFallbackException.class, () -> provider.analyze("DB down"));
    }

    @Test void rateLimitUsesFallbackPath() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThrows(GeminiFallbackException.class, () -> provider.analyze("DB down"));
    }

    @Test void serviceUnavailableUsesFallbackPath() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThrows(GeminiFallbackException.class, () -> provider.analyze("DB down"));
    }

    @Test void timeoutUsesFallbackPath() {
        server.expect(anything()).andRespond(request -> { throw new ResourceAccessException("simulated timeout"); });
        assertThrows(GeminiFallbackException.class, () -> provider.analyze("DB down"));
    }

    @Test void wrapperUsesFallbackAndIdentifiesItHonestly() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        var fallback = new FallbackBlockerAnalysisProvider(provider, new HeuristicBlockerAnalysisProvider());
        var result = fallback.analyze("Spring Boot cannot connect to PostgreSQL");
        assertEquals("heuristic-fallback", result.providerName());
        assertTrue(result.explanation().contains("not an AI model"));
    }

    private void respond(String analysisJson) {
        server.expect(anything()).andRespond(withSuccess(envelope(analysisJson), org.springframework.http.MediaType.APPLICATION_JSON));
    }

    private String envelope(Object analysis) {
        try {
            String text = analysis instanceof String s ? s : mapper.writeValueAsString(analysis);
            return mapper.writeValueAsString(Map.of("candidates", new Object[]{Map.of("content", Map.of("parts", new Object[]{Map.of("text", text)}))}));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
