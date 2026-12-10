
package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.entity.Team;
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
    private GitHubCommitSyncService commitSyncService;
    private GitHubPullRequestSyncService pullRequestSyncService;

    private GitHubWebhookService webhookService;

    private final String secret = "test-webhook-secret";

    @BeforeEach
    void setUp() {
        repositoryRepository = mock(GitHubRepositoryRepository.class);
        commitSyncService = mock(GitHubCommitSyncService.class);
        pullRequestSyncService = mock(GitHubPullRequestSyncService.class);

        webhookService = new GitHubWebhookService(
                repositoryRepository,
                commitSyncService,
                pullRequestSyncService,
                new ObjectMapper(),
                secret
        );
    }


@Test
void validPushEventShouldTriggerCommitSync() throws Exception {

    byte[] payload = """
            {
              "ref": "refs/heads/test/github-review-integration",
              "repository": {
                "id": 12345
              }
            }
            """.getBytes(StandardCharsets.UTF_8);

    GitHubRepository repository = mock(GitHubRepository.class);
    Team team = mock(Team.class);

    when(repository.getTeam()).thenReturn(team);
    when(team.getId()).thenReturn(1L);

    when(repositoryRepository.findByGithubRepoIdAndActiveTrue(12345L))
            .thenReturn(List.of(repository));

    String signature = generateSignature(payload);

    webhookService.processWebhook("push", signature, payload);

    verify(commitSyncService).syncRepositoryBranch(
            repository,
            "test/github-review-integration"
    );

    verify(commitSyncService, never()).syncTeamRepositories(anyLong());
    verifyNoInteractions(pullRequestSyncService);
}


    @Test
    void validPullRequestEventShouldTriggerPullRequestSync() throws Exception {

        byte[] payload = """
                {
                  "repository": {
                    "id": 12345
                  }
                }
                """.getBytes(StandardCharsets.UTF_8);

        GitHubRepository repository = mock(GitHubRepository.class);
        Team team = mock(Team.class);

        when(repository.getTeam()).thenReturn(team);
        when(team.getId()).thenReturn(1L);

        when(repositoryRepository.findByGithubRepoIdAndActiveTrue(12345L))
                .thenReturn(List.of(repository));

        String signature = generateSignature(payload);

        webhookService.processWebhook("pull_request", signature, payload);

        verify(pullRequestSyncService).syncTeamRepositories(1L);
        verifyNoInteractions(commitSyncService);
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
        verifyNoInteractions(commitSyncService);
        verifyNoInteractions(pullRequestSyncService);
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
    }

    @Test
    void unsupportedEventShouldBeIgnored() throws Exception {

        byte[] payload = "{}".getBytes(StandardCharsets.UTF_8);

        String signature = generateSignature(payload);

        webhookService.processWebhook("issues", signature, payload);

        verifyNoInteractions(repositoryRepository);
        verifyNoInteractions(commitSyncService);
        verifyNoInteractions(pullRequestSyncService);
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