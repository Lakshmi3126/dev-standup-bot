package com.example.standupbot.dto;

import com.example.standupbot.entity.GitHubCommit;

import java.time.OffsetDateTime;

public record GitHubActivityResponse(
        Long id,
        Long repositoryId,
        String repositoryName,
        String commitSha,
        Long authorGithubId,
        String authorUsername,
        String authorName,
        Long memberId,
        String message,
        OffsetDateTime committedAt,
        String commitUrl
) {
    public static GitHubActivityResponse from(
            GitHubCommit commit,
            Long memberId
    ) {
        return new GitHubActivityResponse(
                commit.getId(),
                commit.getRepository().getId(),
                commit.getRepository().getFullName(),
                commit.getCommitSha(),
                commit.getAuthorGithubId(),
                commit.getAuthorUsername(),
                commit.getAuthorName(),
                memberId,
                commit.getMessage(),
                commit.getCommittedAt(),
                commit.getCommitUrl()
        );
    }
}