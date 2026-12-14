package com.example.standupbot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GitHubAppServiceTest {

    @Test
    void shouldGenerateGitHubAppJwt() {

        GitHubAppService service = new GitHubAppService(
                "6072144",
                "secrets/dev-standup-bot.2026-12-05.private-key.pem",
                new ObjectMapper()
        );

        String jwt = service.generateAppJwt();

        assertNotNull(jwt);
        assertEquals(3, jwt.split("\\.").length);
        assertFalse(jwt.isBlank());

        System.out.println("GitHub App JWT generated successfully!");
    }
    @Test
    void shouldAuthenticateWithGitHub() {

        GitHubAppService service = new GitHubAppService(
                "6072144",
                "secrets/dev-standup-bot.2026-12-05.private-key.pem",
                new ObjectMapper()
        );

        String jwt = service.generateAppJwt();

        String response = org.springframework.web.client.RestClient.create()
                .get()
                .uri("https://api.github.com/app")
                .header("Authorization", "Bearer " + jwt)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .retrieve()
                .body(String.class);

        assertNotNull(response);
        assertTrue(response.contains("Dev StandUp Bot"));

        System.out.println("GitHub App authentication successful!");
    }

    @Test
    void shouldGenerateInstallationAccessToken() {

        GitHubAppService service = new GitHubAppService(
                "6072144",
                "secrets/dev-standup-bot.2026-12-05.private-key.pem",
                new ObjectMapper()
        );

        String token = service.generateInstallationToken(189352180L);

        assertNotNull(token);
        assertFalse(token.isBlank());

        System.out.println("Installation token generated successfully!");
    }
}