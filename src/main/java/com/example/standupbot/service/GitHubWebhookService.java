
package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.repository.GitHubRepositoryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class GitHubWebhookService {

private static final Logger log =
        LoggerFactory.getLogger(GitHubWebhookService.class);
    private final GitHubRepositoryRepository repositoryRepository;
    private final GitHubCommitSyncService commitSyncService;
    private final GitHubPullRequestSyncService pullRequestSyncService;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;

    public GitHubWebhookService(
            GitHubRepositoryRepository repositoryRepository,
            GitHubCommitSyncService commitSyncService,
            GitHubPullRequestSyncService pullRequestSyncService,
            ObjectMapper objectMapper,
            @Value("${github.webhook.secret:}") String webhookSecret
    ) {
        this.repositoryRepository = repositoryRepository;
        this.commitSyncService = commitSyncService;
        this.pullRequestSyncService = pullRequestSyncService;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret;
    }

    public void processWebhook(
            String event,
            String signature,
            byte[] payload
    ) {

        // 1. Verify webhook signature.
        verifySignature(signature, payload);
        log.info("GitHub webhook received: event={}", event);
        // Ignore unsupported GitHub events.
if (!List.of(
        "push",
        "pull_request",
        "pull_request_review"
).contains(event)) {
    return;
}

        // 2. Parse the payload.
        JsonNode root;

        try {
            root = objectMapper.readTree(payload);
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid webhook payload"
            );
        }

        // 3. Identify the GitHub repository.
        JsonNode repositoryNode = root.path("repository");
        JsonNode idNode = repositoryNode.path("id");

        if (!idNode.canConvertToLong()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Repository ID is missing from webhook payload"
            );
        }

        Long githubRepoId = idNode.asLong();
        log.info("Webhook repository ID: {}", githubRepoId);

        // 4. Find all active connections for this repository.
        List<GitHubRepository> repositories =
                repositoryRepository.findByGithubRepoIdAndActiveTrue(
                        githubRepoId
                );

        if (repositories.isEmpty()) {
            return;
        }
        log.info("Active repository mappings found: {}", repositories.size());

        // 5. Trigger the relevant synchronization.
        for (GitHubRepository repository : repositories) {

            Long teamId = repository.getTeam().getId();

            switch (event) {

                
case "push" -> {
    String ref = root.path("ref").asText("");

    // Only process branch pushes, not tag pushes.
    if (ref.startsWith("refs/heads/")) {
        String branch = ref.substring("refs/heads/".length());

        log.info("Push event received for branch: {}", branch);

        log.info(
                "Starting branch-specific commit sync for repository {}",
                repository.getFullName()
        );

        commitSyncService.syncRepositoryBranch(
                repository,
                branch
        );
    }
}


                case "pull_request", "pull_request_review" ->
                        pullRequestSyncService.syncTeamRepositories(teamId);

                default -> {
                    // Ignore events not handled by this integration.
                }
            }
        }
    }

    private void verifySignature(
            String signature,
            byte[] payload
    ) {

        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "GitHub webhook secret is not configured"
            );
        }

        if (signature == null || !signature.startsWith("sha256=")) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Missing or invalid webhook signature"
            );
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec key = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(key);

            byte[] expected = mac.doFinal(payload);

            byte[] received = HexFormat.of().parseHex(
                    signature.substring("sha256=".length())
            );

            if (!MessageDigest.isEqual(expected, received)) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Webhook signature verification failed"
                );
            }

        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid webhook signature"
            );
        }
    }
}
