
package com.example.standupbot.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class GitHubClient {

    private final RestClient restClient;

    public GitHubClient() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    // Fetch repository details using its stable GitHub repository ID.
    public GitHubRepositoryDetails fetchRepository(
            Long githubRepoId,
            String installationToken
    ) {
        if (githubRepoId == null || githubRepoId <= 0
                || installationToken == null
                || installationToken.isBlank()) {
            throw new IllegalArgumentException(
                    "Repository ID and installation token are required"
            );
        }

        return restClient.get()
                .uri("/repositories/{repositoryId}", githubRepoId)
                .header("Authorization", "Bearer " + installationToken)
                .retrieve()
                .body(GitHubRepositoryDetails.class);
    }

    public List<GitHubCommit> fetchCommits(
            String owner,
            String repo,
            String installationToken
    ) {
        if (owner == null || owner.isBlank()
                || repo == null || repo.isBlank()
                || installationToken == null
                || installationToken.isBlank()) {
            throw new IllegalArgumentException(
                    "Owner, repository and token are required"
            );
        }

        List<GitHubCommit> commits = restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/commits?per_page=100",
                        owner,
                        repo
                )
                .header("Authorization", "Bearer " + installationToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<GitHubCommit>>() {});

        return commits == null ? List.of() : commits;
    }

    // GitHub repository response.
    public record GitHubRepositoryDetails(
            Long id,
            String name,

            @JsonProperty("full_name")
            String fullName,

            GitHubRepositoryOwner owner
    ) {}

    public record GitHubRepositoryOwner(
            String login
    ) {}

    // Represents one GitHub commit.
    public record GitHubCommit(
            String sha,

            @JsonProperty("html_url")
            String htmlUrl,

            CommitDetails commit,

            GitHubUser author
    ) {}

    public record CommitDetails(
            String message,
            CommitAuthor author
    ) {}

    public record CommitAuthor(
            String name,
            String email,
            String date
    ) {}

    public record GitHubUser(
        Long id,
        String login
    ) {}
}
