package com.example.standupbot.dto;

import com.example.standupbot.entity.GitHubPullRequest;

import java.time.OffsetDateTime;

public record GitHubPullRequestResponse(
        Long id,
        Long repositoryId,
        String repositoryName,
        Integer prNumber,
        String title,
        Long authorGithubId,
        String authorUsername,
        Long memberId,
        String state,
        boolean merged,
        OffsetDateTime githubCreatedAt,
        OffsetDateTime githubUpdatedAt,
        OffsetDateTime mergedAt,
        String prUrl
) {
    public static GitHubPullRequestResponse from(
            GitHubPullRequest pullRequest,
            Long memberId
    ) {
        return new GitHubPullRequestResponse(
                pullRequest.getId(),
                pullRequest.getRepository().getId(),
                pullRequest.getRepository().getFullName(),
                pullRequest.getPrNumber(),
                pullRequest.getTitle(),
                pullRequest.getAuthorGithubId(),
                pullRequest.getAuthorUsername(),
                memberId,
                pullRequest.getState(),
                pullRequest.isMerged(),
                pullRequest.getGithubCreatedAt(),
                pullRequest.getGithubUpdatedAt(),
                pullRequest.getMergedAt(),
                pullRequest.getPrUrl()
        );
    }
}