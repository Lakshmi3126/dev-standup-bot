
package com.example.standupbot.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.core.ParameterizedTypeReference;

import java.util.List;

@Service
public class GitHubClient {

    private final RestClient restClient;

    public GitHubClient() {
        this.restClient = RestClient.create();
    }

    public List<GitHubCommit> fetchCommits(
            String owner,
            String repo,
            String installationToken) {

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
                    "https://api.github.com/repos/{owner}/{repo}/commits?per_page=100",
                    owner,
                    repo
                )
                .header(
                    "Authorization",
                    "Bearer " + installationToken
                )
                .header(
                    "Accept",
                    "application/vnd.github+json"
                )
                .header(
                    "X-GitHub-Api-Version",
                    "2022-11-28"
                )
                .retrieve()
                .body(new ParameterizedTypeReference<List<GitHubCommit>>() {});

        return commits == null ? List.of() : commits;
    }

    // Represents one GitHub commit
    public record GitHubCommit(
            String sha,

            @JsonProperty("html_url")
            String htmlUrl,

            CommitDetails commit,

            GitHubUser author
    ) {}

    // Commit information
    public record CommitDetails(
            String message,
            CommitAuthor author
    ) {}

    // Commit author details
    public record CommitAuthor(
            String name,
            String email,
            String date
    ) {}

    // GitHub account information
    public record GitHubUser(
            String login
    ) {}
}
