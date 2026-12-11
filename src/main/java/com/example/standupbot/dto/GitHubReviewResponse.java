package com.example.standupbot.dto;

import com.example.standupbot.entity.GitHubReview;

import java.time.OffsetDateTime;

public record GitHubReviewResponse(
        Long id,
        Long repositoryId,
        String repositoryName,
        Integer prNumber,
        String prTitle,
        Long reviewerGithubId,
        String reviewerUsername,
        Long memberId,
        String state,
        OffsetDateTime submittedAt,
        String reviewUrl
) {
    public static GitHubReviewResponse from(
            GitHubReview review,
            Long memberId
    ) {
        return new GitHubReviewResponse(
                review.getId(),
                review.getPullRequest().getRepository().getId(),
                review.getPullRequest().getRepository().getFullName(),
                review.getPullRequest().getPrNumber(),
                review.getPullRequest().getTitle(),
                review.getReviewerGithubId(),
                review.getReviewerUsername(),
                memberId,
                review.getState(),
                review.getSubmittedAt(),
                review.getReviewUrl()
        );
    }
}