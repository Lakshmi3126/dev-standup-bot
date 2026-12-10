
package com.example.standupbot.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record GitHubClaimVerificationResponse(
        Long standupId,
        Long teamId,
        Long memberId,
        LocalDate standupDate,
        String claim,
        String status,
        int evidenceCount,
        List<String> matchingTerms,
        String explanation,
        List<CommitEvidence> evidence,
        List<PullRequestEvidence> pullRequestEvidence,
        List<ReviewEvidence> reviewEvidence
) {
    public record CommitEvidence(
            String commitSha,
            String message,
            String commitUrl,
            OffsetDateTime committedAt
    ) {}

    public record PullRequestEvidence(
            int prNumber,
            String title,
            String state,
            boolean merged,
            String prUrl,
            OffsetDateTime createdAt
    ) {}

    public record ReviewEvidence(
            String reviewerUsername,
            String state,
            OffsetDateTime submittedAt,
            String reviewUrl,
            int prNumber
    ) {}
}
