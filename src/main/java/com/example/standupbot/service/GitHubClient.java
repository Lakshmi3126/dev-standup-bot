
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

    // Fetch the latest 100 commits.
    
// Fetch commits from the repository's default branch.
public List<GitHubCommit> fetchCommits(
        String owner,
        String repo,
        String installationToken
) {
    validateRepositoryArguments(owner, repo, installationToken);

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

// Fetch commits from a specific branch.
public List<GitHubCommit> fetchCommits(
        String owner,
        String repo,
        String branch,
        String installationToken
) {
    validateRepositoryArguments(owner, repo, installationToken);

    if (branch == null || branch.isBlank()) {
        throw new IllegalArgumentException("Branch is required");
    }

    List<GitHubCommit> commits = restClient.get()
            .uri(
                    "/repos/{owner}/{repo}/commits?sha={branch}&per_page=100",
                    owner,
                    repo,
                    branch
            )
            .header("Authorization", "Bearer " + installationToken)
            .retrieve()
            .body(new ParameterizedTypeReference<List<GitHubCommit>>() {});

    return commits == null ? List.of() : commits;
}


    // NEW: Fetch pull requests (open and closed).
    public List<GitHubPullRequest> fetchPullRequests(
            String owner,
            String repo,
            String installationToken
    ) {
        validateRepositoryArguments(owner, repo, installationToken);

        List<GitHubPullRequest> pullRequests = restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/pulls?state=all&per_page=100",
                        owner,
                        repo
                )
                .header("Authorization", "Bearer " + installationToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<GitHubPullRequest>>() {});

        return pullRequests == null ? List.of() : pullRequests;
    }

    // NEW: Fetch reviews for a particular pull request.
    public List<GitHubReview> fetchReviews(
            String owner,
            String repo,
            Integer pullNumber,
            String installationToken
    ) {
        validateRepositoryArguments(owner, repo, installationToken);

        if (pullNumber == null || pullNumber <= 0) {
            throw new IllegalArgumentException(
                    "Pull request number must be positive"
            );
        }

        List<GitHubReview> reviews = restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/pulls/{pullNumber}/reviews?per_page=100",
                        owner,
                        repo,
                        pullNumber
                )
                .header("Authorization", "Bearer " + installationToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<GitHubReview>>() {});

        return reviews == null ? List.of() : reviews;
    }

    private void validateRepositoryArguments(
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
    }

    public record GitHubRepositoryDetails(
            Long id,
            String name,
            @JsonProperty("full_name")
            String fullName,
            GitHubRepositoryOwner owner
    ) {}

    public record GitHubRepositoryOwner(String login) {}

    public record GitHubCommit(
            String sha,
            @JsonProperty("html_url")
            String htmlUrl,
            CommitDetails commit,
            GitHubUser author
    ) {}

    public record CommitDetails(String message, CommitAuthor author) {}

    public record CommitAuthor(String name, String email, String date) {}

    public record GitHubUser(Long id, String login) {}

    // NEW: GitHub pull request response.
    public record GitHubPullRequest(
            Long id,
            Integer number,
            String title,
            String state,
            Boolean merged,

            @JsonProperty("created_at")
            String createdAt,

            @JsonProperty("updated_at")
            String updatedAt,

            @JsonProperty("merged_at")
            String mergedAt,

            @JsonProperty("html_url")
            String htmlUrl,

            GitHubUser user
    ) {}

    // NEW: GitHub pull request review response.
    public record GitHubReview(
            Long id,
            String state,

            @JsonProperty("submitted_at")
            String submittedAt,

            @JsonProperty("html_url")
            String htmlUrl,

            GitHubUser user
    ) {}
}
