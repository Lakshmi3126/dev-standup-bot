package com.example.standupbot.config;
import com.example.standupbot.intelligence.*;
import com.example.standupbot.repository.BlockerRepository;
import com.example.standupbot.service.MemberService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
@EnableConfigurationProperties(GeminiApiProperties.class)
public class BlockerIntelligenceConfiguration {
    private static final Logger log = LoggerFactory.getLogger(BlockerIntelligenceConfiguration.class);

    @Bean
    @ConditionalOnMissingBean(BlockerAnalysisProvider.class)
    BlockerAnalysisProvider blockerAnalysisProvider(GeminiApiProperties properties, ObjectMapper mapper) {
        HeuristicBlockerAnalysisProvider heuristic = new HeuristicBlockerAnalysisProvider();
        if (!properties.isConfigured()) {
            log.warn("GEMINI_API_KEY is not configured; blocker analysis will use heuristic rules (not an AI model)");
            return heuristic;
        }
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        RestClient client = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .requestFactory(requestFactory)
                .build();
        BlockerAnalysisProvider gemini = new GeminiBlockerAnalysisProvider(properties, client, mapper);
        log.info("Gemini blocker analysis enabled with model {}", properties.model());
        return new FallbackBlockerAnalysisProvider(gemini, heuristic);
    }

    @Bean
    @ConditionalOnMissingBean(MemberSkillsDirectory.class)
    MemberSkillsDirectory memberSkillsDirectory(
            MemberService memberService,
            BlockerRepository blockerRepository) {
        return new MemberServiceSkillsDirectory(memberService, blockerRepository);
    }
}
