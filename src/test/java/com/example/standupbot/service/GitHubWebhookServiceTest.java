
package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.repository.GitHubRepositoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class GitHubWebhookServiceTest {

    private GitHubRepositoryRepository repositoryRepository;
    private GitHubWebhookAsyncService asyncService;
    private GitHubWebhookService webhookService;

    private final String secret = "test-webhook-secret";

    @BeforeEach
    void setUp() {
        repositoryRepository = mock(GitHubRepositoryRepository.class);
        asyncService = mock(GitHubWebhookAsyncService.class);

        webhookService = new GitHubWebhookService(
                repositoryRepository,
                asyncService,
                new ObjectMapper(),
                secret
        );
    }

    @Test
    void validPushEventShouldTriggerAsyncSync() throws Exception {
        byte[] payload = """
                {
                  "ref": "refs/heads/test/github-review-integration",
                  "repository": {
                    "id": 12345
                  }
                }
                """.getBytes(StandardCharsets.UTF_8);

        GitHubRepository repository = mock(GitHubRepository.class);

        when(repositoryRepository.findByGithubRepoIdAndActiveTrue(12345L))
                .thenReturn(List.of(repository));

        String signature = generateSignature(payload);

        webhookService.processWebhook("push", signature, payload);

        verify(asyncService).synchronize(
                "push",
                "test/github-review-integration",
                List.of(repository)
        );
    }

    @Test
    void validPullRequestEventShouldTriggerAsyncSync() throws Exception {
        byte[] payload = """
                {
                  "repository": {
                    "id": 12345
                  }
                }
                """.getBytes(StandardCharsets.UTF_8);

        GitHubRepository repository = mock(GitHubRepository.class);

        when(repositoryRepository.findByGithubRepoIdAndActiveTrue(12345L))
                .thenReturn(List.of(repository));

        String signature = generateSignature(payload);

        webhookService.processWebhook("pull_request", signature, payload);

        verify(asyncService).synchronize(
                "pull_request",
                null,
                List.of(repository)
        );
    }

    @Test
    void validPullRequestReviewEventShouldTriggerAsyncSync() throws Exception {
        byte[] payload = """
                {
                  "repository": {
                    "id": 12345
                  }
                }
                """.getBytes(StandardCharsets.UTF_8);

        GitHubRepository repository = mock(GitHubRepository.class);

        when(repositoryRepository.findByGithubRepoIdAndActiveTrue(12345L))
                .thenReturn(List.of(repository));

        String signature = generateSignature(payload);

        webhookService.processWebhook(
                "pull_request_review",
                signature,
                payload
        );

        verify(asyncService).synchronize(
                "pull_request_review",
                null,
                List.of(repository)
        );
    }

    @Test
    void invalidSignatureShouldBeRejected() {
        byte[] payload = """
                {
                  "repository": {
                    "id": 12345
                  }
                }
                """.getBytes(StandardCharsets.UTF_8);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> webhookService.processWebhook(
                        "push",
                        "sha256=invalidsignature",
                        payload
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());

        verifyNoInteractions(repositoryRepository);
        verifyNoInteractions(asyncService);
    }

    @Test
    void missingSignatureShouldBeRejected() {
        byte[] payload = "{}".getBytes(StandardCharsets.UTF_8);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> webhookService.processWebhook(
                        "push",
                        null,
                        payload
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());

        verifyNoInteractions(repositoryRepository);
        verifyNoInteractions(asyncService);
    }

    @Test
    void unsupportedEventShouldBeIgnored() throws Exception {
        byte[] payload = "{}".getBytes(StandardCharsets.UTF_8);
        String signature = generateSignature(payload);

        webhookService.processWebhook("issues", signature, payload);

        verifyNoInteractions(repositoryRepository);
        verifyNoInteractions(asyncService);
    }

    @Test
    void tagPushEventShouldNotTriggerSync() throws Exception {
        byte[] payload = """
                {
                  "ref": "refs/tags/v1.0.0",
                  "repository": {
                    "id": 12345
                  }
                }
                """.getBytes(StandardCharsets.UTF_8);

        GitHubRepository repository = mock(GitHubRepository.class);

        when(repositoryRepository.findByGithubRepoIdAndActiveTrue(12345L))
                .thenReturn(List.of(repository));

        String signature = generateSignature(payload);

        webhookService.processWebhook("push", signature, payload);

        verifyNoInteractions(asyncService);
    }

    private String generateSignature(byte[] payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");

        SecretKeySpec key = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );

        mac.init(key);

        byte[] hash = mac.doFinal(payload);

        return "sha256=" + HexFormat.of().formatHex(hash);
    }
}
