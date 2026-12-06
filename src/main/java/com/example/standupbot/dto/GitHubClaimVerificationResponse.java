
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
        List<CommitEvidence> evidence
) {
    public record CommitEvidence(
            String commitSha,
            String message,
            String commitUrl,
            OffsetDateTime committedAt
    ) {}
}
