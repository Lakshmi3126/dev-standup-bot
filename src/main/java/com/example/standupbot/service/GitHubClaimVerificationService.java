
package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubClaimVerificationResponse;
import com.example.standupbot.entity.GitHubCommit;
import com.example.standupbot.entity.GitHubPullRequest;
import com.example.standupbot.entity.GitHubReview;
import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.Standup;
import com.example.standupbot.entity.Team;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.repository.GitHubCommitRepository;
import com.example.standupbot.repository.GitHubPullRequestRepository;
import com.example.standupbot.repository.GitHubReviewRepository;
import com.example.standupbot.repository.MemberRepository;
import com.example.standupbot.repository.StandupRepository;
import com.example.standupbot.repository.TeamRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class GitHubClaimVerificationService {

    private final StandupRepository standupRepository;
    private final TeamRepository teamRepository;
    private final MemberRepository memberRepository;
    private final GitHubCommitRepository commitRepository;
    private final GitHubPullRequestRepository pullRequestRepository;
    private final GitHubReviewRepository reviewRepository;

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "and", "or", "to", "of", "in",
            "on", "for", "with", "from", "by", "is", "was",
            "were", "been", "being", "i", "we", "my", "our",
            "this", "that", "it", "worked", "work", "working",
            "completed", "implemented", "fixed", "done",
            "review", "reviewed", "reviewing", "approve",
            "approved", "feedback", "comment"
    );

    private static final Pattern NON_ALPHANUMERIC =
            Pattern.compile("[^a-z0-9]+");

    public GitHubClaimVerificationService(
            StandupRepository standupRepository,
            TeamRepository teamRepository,
            MemberRepository memberRepository,
            GitHubCommitRepository commitRepository,
            GitHubPullRequestRepository pullRequestRepository,
            GitHubReviewRepository reviewRepository
    ) {
        this.standupRepository = standupRepository;
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.commitRepository = commitRepository;
        this.pullRequestRepository = pullRequestRepository;
        this.reviewRepository = reviewRepository;
    }

    @Transactional(readOnly = true)
    public GitHubClaimVerificationResponse verifyClaim(
            Long teamId,
            Long standupId
    ) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Team not found"));

        Standup standup = standupRepository.findById(standupId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Standup not found"));

        if (!standup.getTeamId().equals(teamId)) {
            throw new ResourceNotFoundException(
                    "Standup not found in this team"
            );
        }

        Member member = memberRepository
                .findByIdAndTeamId(standup.getMemberId(), teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Member not found in this team"
                        ));

        String claim = standup.getYesterday();

        if (claim == null || claim.isBlank()) {
            return emptyResponse(
                    standup,
                    "NEEDS_REVIEW",
                    "The yesterday claim is empty."
            );
        }

        if (member.getGithubUserId() == null) {
            return emptyResponse(
                    standup,
                    "NEEDS_REVIEW",
                    "This member does not have a mapped GitHub account."
            );
        }

        Set<String> claimTerms = extractTerms(claim);

        if (claimTerms.size() < 2) {
            return emptyResponse(
                    standup,
                    "NEEDS_REVIEW",
                    "The claim does not contain enough specific keywords to compare."
            );
        }

        // Find the previous working weekday.
        // Monday -> Friday, Sunday -> Friday.
        LocalDate workDate = previousWorkingDay(
                standup.getStandupDate()
        );

        ZoneId teamZone = ZoneId.of(team.getTimezone());

        OffsetDateTime from = workDate
                .atStartOfDay(teamZone)
                .toInstant()
                .atOffset(ZoneOffset.UTC);

        OffsetDateTime to = workDate
                .plusDays(1)
                .atStartOfDay(teamZone)
                .toInstant()
                .atOffset(ZoneOffset.UTC);

        Long githubUserId = member.getGithubUserId();

        // 1. Fetch commits.
        List<GitHubCommit> commits =
                commitRepository.findCommitsForVerification(
                        teamId,
                        githubUserId,
                        from,
                        to
                );

        // 2. Fetch pull requests created by the member.
        List<GitHubPullRequest> pullRequests =
                pullRequestRepository.findPullRequestsForVerification(
                        teamId,
                        githubUserId,
                        from,
                        to
                );

        // 3. Fetch reviews submitted by the member.
        List<GitHubReview> reviews =
                reviewRepository.findReviewsForVerification(
                        teamId,
                        githubUserId,
                        from,
                        to
                );

        boolean reviewClaim = isReviewClaim(claim);

        Set<String> matchingTerms = new HashSet<>();

        // Match claim keywords against commit messages.
        for (GitHubCommit commit : commits) {
            Set<String> commitTerms = extractTerms(commit.getMessage());

            for (String term : claimTerms) {
                if (commitTerms.contains(term)) {
                    matchingTerms.add(term);
                }
            }
        }

        // Match claim keywords against PR titles.
        for (GitHubPullRequest pr : pullRequests) {
            Set<String> prTerms = extractTerms(pr.getTitle());

            for (String term : claimTerms) {
                if (prTerms.contains(term)) {
                    matchingTerms.add(term);
                }
            }
        }

        // Keep only commits with matching keywords.
        List<GitHubCommit> matchingCommits = commits.stream()
                .filter(commit ->
                        extractTerms(commit.getMessage())
                                .stream()
                                .anyMatch(claimTerms::contains)
                )
                .toList();

        // Keep only PRs with matching keywords.
        List<GitHubPullRequest> matchingPullRequests =
                pullRequests.stream()
                        .filter(pr ->
                                extractTerms(pr.getTitle())
                                        .stream()
                                        .anyMatch(claimTerms::contains)
                        )
                        .toList();

        // A review is evidence only if its associated PR title
// matches at least one meaningful claim keyword.
List<GitHubReview> matchingReviews = reviewClaim
        ? reviews.stream()
                .filter(review -> review.getPullRequest() != null)
                .filter(review -> {
                    Set<String> prTerms = extractTerms(
                            review.getPullRequest().getTitle()
                    );

                    Set<String> matchedTerms = new HashSet<>(prTerms);
                    matchedTerms.retainAll(claimTerms);

                    matchingTerms.addAll(matchedTerms);

                    return !matchedTerms.isEmpty();
                })
                .toList()
        : List.of();
        // Convert commit entities into response evidence.
        List<GitHubClaimVerificationResponse.CommitEvidence>
                commitEvidence = matchingCommits.stream()
                .map(commit ->
                        new GitHubClaimVerificationResponse.CommitEvidence(
                                commit.getCommitSha(),
                                commit.getMessage(),
                                commit.getCommitUrl(),
                                commit.getCommittedAt()
                        ))
                .toList();

        // Convert PR entities into response evidence.
        List<GitHubClaimVerificationResponse.PullRequestEvidence>
                pullRequestEvidence = matchingPullRequests.stream()
                .map(pr ->
                        new GitHubClaimVerificationResponse.PullRequestEvidence(
                                pr.getPrNumber(),
                                pr.getTitle(),
                                pr.getState(),
                                pr.isMerged(),
                                pr.getPrUrl(),
                                pr.getGithubCreatedAt()
                        ))
                .toList();

        // Convert review entities into response evidence.
        List<GitHubClaimVerificationResponse.ReviewEvidence>
                reviewEvidence = matchingReviews.stream()
                .map(review ->
                        new GitHubClaimVerificationResponse.ReviewEvidence(
                                review.getReviewerUsername(),
                                review.getState(),
                                review.getSubmittedAt(),
                                review.getReviewUrl(),
                                review.getPullRequest().getPrNumber()
                        ))
                .toList();

        int evidenceCount =
                commitEvidence.size()
                + pullRequestEvidence.size()
                + reviewEvidence.size();

        double matchRatio =
                (double) matchingTerms.size() / claimTerms.size();

        String status;
        String explanation;

        if (reviewClaim && !reviewEvidence.isEmpty()) {

            status = "SUPPORTED";

            explanation =
                    "GitHub records show that this member submitted "
                    + reviewEvidence.size()
                    + " review(s) during the claimed work period. "
                    + "This supports review activity, but does not prove "
                    + "the content or quality of the review.";

        } else if (matchingTerms.size() >= 2 && matchRatio >= 0.60) {

            status = "SUPPORTED";

            explanation =
                    "Multiple claim keywords match the member's "
                    + "GitHub commit messages or pull request titles.";

        } else if (!matchingTerms.isEmpty()) {

            status = "PARTIALLY_SUPPORTED";

            explanation =
                    "Some claim keywords match GitHub commit messages "
                    + "or pull request titles, but the evidence is incomplete.";

        } else {

            status = "NO_MATCHING_EVIDENCE";

            explanation =
                    "No matching GitHub evidence was found for the claim. "
                    + "This does not prove that the work was not completed.";
        }

        return new GitHubClaimVerificationResponse(
                standup.getId(),
                standup.getTeamId(),
                standup.getMemberId(),
                standup.getStandupDate(),
                claim,
                status,
                evidenceCount,
                matchingTerms.stream().sorted().toList(),
                explanation,
                commitEvidence,
                pullRequestEvidence,
                reviewEvidence
        );
    }

    private LocalDate previousWorkingDay(LocalDate standupDate) {

        LocalDate workDate = standupDate.minusDays(1);

        while (workDate.getDayOfWeek().getValue() >= 6) {
            workDate = workDate.minusDays(1);
        }

        return workDate;
    }

    private boolean isReviewClaim(String claim) {

        String normalized = claim.toLowerCase(Locale.ROOT);

        return normalized.matches(
                ".*\\b(review|reviewed|reviewing|approve|approved|"
                + "feedback|comments|commented)\\b.*"
        );
    }

    private Set<String> extractTerms(String text) {

        if (text == null || text.isBlank()) {
            return Set.of();
        }

        return Arrays.stream(
                        NON_ALPHANUMERIC
                                .matcher(text.toLowerCase(Locale.ROOT))
                                .replaceAll(" ")
                                .split("\\s+")
                )
                .filter(term -> term.length() > 2)
                .filter(term -> !STOP_WORDS.contains(term))
                .collect(Collectors.toSet());
    }

    private GitHubClaimVerificationResponse emptyResponse(
            Standup standup,
            String status,
            String explanation
    ) {
        return new GitHubClaimVerificationResponse(
                standup.getId(),
                standup.getTeamId(),
                standup.getMemberId(),
                standup.getStandupDate(),
                standup.getYesterday(),
                status,
                0,
                List.of(),
                explanation,
                List.of(),
                List.of(),
                List.of()
        );
    }
}
