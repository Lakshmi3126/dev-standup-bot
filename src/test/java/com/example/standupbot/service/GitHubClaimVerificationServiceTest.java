
package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubClaimVerificationResponse;
import com.example.standupbot.entity.GitHubCommit;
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
import com.example.standupbot.entity.GitHubPullRequest;
import com.example.standupbot.entity.GitHubReview;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GitHubClaimVerificationServiceTest {

    @Mock
    private StandupRepository standupRepository;

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private GitHubCommitRepository commitRepository;

    @Mock
    private GitHubPullRequestRepository pullRequestRepository;

    @Mock
    private GitHubReviewRepository reviewRepository;

    @InjectMocks
    private GitHubClaimVerificationService verificationService;

    private Standup standup;
    private Team team;
    private Member member;

    @BeforeEach
    void setUp() {

        team = new Team();
        team.setTimezone("Asia/Kolkata");

        standup = new Standup();
        standup.setId(1L);
        standup.setTeamId(2L);
        standup.setMemberId(2L);
        standup.setStandupDate(LocalDate.of(2026, 11, 29));
        standup.setYesterday("Database migration");

        member = new Member();
        member.setGithubUserId(218457634L);
        member.setGithubUsername("Lakshmi3126");

        lenient().when(teamRepository.findById(2L))
                .thenReturn(Optional.of(team));

        lenient().when(standupRepository.findById(1L))
                .thenReturn(Optional.of(standup));

        lenient().when(memberRepository.findByIdAndTeamId(2L, 2L))
                .thenReturn(Optional.of(member));

        // Default: no matching pull requests or reviews.
        lenient().when(
                pullRequestRepository.findPullRequestsForVerification(
                        anyLong(),
                        anyLong(),
                        any(OffsetDateTime.class),
                        any(OffsetDateTime.class)
                )
        ).thenReturn(List.of());

        lenient().when(
                reviewRepository.findReviewsForVerification(
                        anyLong(),
                        anyLong(),
                        any(OffsetDateTime.class),
                        any(OffsetDateTime.class)
                )
        ).thenReturn(List.of());
    }

    private GitHubCommit createCommit(String message) {

        GitHubCommit commit = new GitHubCommit();

        commit.setCommitSha("abc123");
        commit.setMessage(message);
        commit.setCommitUrl(
                "https://github.com/example/repo/commit/abc123"
        );
        commit.setCommittedAt(
                OffsetDateTime.parse("2026-11-28T10:00:00Z")
        );

        return commit;
    }

private GitHubPullRequest createPullRequest(String title) {

    GitHubPullRequest pr = new GitHubPullRequest();

    pr.setPrNumber(15);
    pr.setTitle(title);
    pr.setState("open");
    pr.setMerged(false);
    pr.setPrUrl("https://github.com/example/repo/pull/15");
    pr.setGithubCreatedAt(
            OffsetDateTime.parse("2026-11-27T10:00:00Z")
    );

    return pr;
}

private GitHubReview createReview(GitHubPullRequest pr) {

    GitHubReview review = new GitHubReview();

    review.setReviewerUsername("Lakshmi3126");
    review.setState("COMMENTED");
    review.setSubmittedAt(
            OffsetDateTime.parse("2026-11-27T11:00:00Z")
    );
    review.setReviewUrl(
            "https://github.com/example/repo/pull/15#pullrequestreview-123"
    );
    review.setPullRequest(pr);

    return review;
}
    @Test
    void shouldReturnSupportedWhenMultipleClaimTermsMatch() {

        GitHubCommit commit =
                createCommit("Database migration completed");

        when(commitRepository.findCommitsForVerification(
                eq(2L),
                eq(218457634L),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class)
        )).thenReturn(List.of(commit));

        GitHubClaimVerificationResponse response =
                verificationService.verifyClaim(2L, 1L);

        assertEquals("SUPPORTED", response.status());
        assertEquals(1, response.evidenceCount());
        assertTrue(response.matchingTerms().contains("database"));
        assertTrue(response.matchingTerms().contains("migration"));
        assertEquals(1, response.evidence().size());
        assertTrue(response.pullRequestEvidence().isEmpty());
        assertTrue(response.reviewEvidence().isEmpty());
    }

    @Test
    void shouldReturnPartiallySupportedWhenSomeTermsMatch() {

        GitHubCommit commit =
                createCommit("Migration script updated");

        when(commitRepository.findCommitsForVerification(
                eq(2L),
                eq(218457634L),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class)
        )).thenReturn(List.of(commit));

        GitHubClaimVerificationResponse response =
                verificationService.verifyClaim(2L, 1L);

        assertEquals("PARTIALLY_SUPPORTED", response.status());
        assertEquals(1, response.evidenceCount());

        assertEquals(
                List.of("migration"),
                response.matchingTerms()
        );
    }

    @Test
    void shouldReturnNoMatchingEvidenceWhenNoTermsMatch() {

        GitHubCommit commit =
                createCommit("Update README documentation");

        when(commitRepository.findCommitsForVerification(
                eq(2L),
                eq(218457634L),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class)
        )).thenReturn(List.of(commit));

        GitHubClaimVerificationResponse response =
                verificationService.verifyClaim(2L, 1L);

        assertEquals("NO_MATCHING_EVIDENCE", response.status());
        assertEquals(0, response.evidenceCount());
        assertTrue(response.matchingTerms().isEmpty());
        assertTrue(response.evidence().isEmpty());
    }

    @Test
    void shouldReturnNeedsReviewWhenGithubAccountIsNotMapped() {

        member.setGithubUserId(null);

        GitHubClaimVerificationResponse response =
                verificationService.verifyClaim(2L, 1L);

        assertEquals("NEEDS_REVIEW", response.status());
        assertEquals(0, response.evidenceCount());

        verify(commitRepository, never())
                .findCommitsForVerification(
                        anyLong(),
                        anyLong(),
                        any(OffsetDateTime.class),
                        any(OffsetDateTime.class)
                );

        verify(pullRequestRepository, never())
                .findPullRequestsForVerification(
                        anyLong(),
                        anyLong(),
                        any(OffsetDateTime.class),
                        any(OffsetDateTime.class)
                );

        verify(reviewRepository, never())
                .findReviewsForVerification(
                        anyLong(),
                        anyLong(),
                        any(OffsetDateTime.class),
                        any(OffsetDateTime.class)
                );
    }

    @Test
    void shouldUseCorrectTeamTimezoneForCommitDateRange() {

        when(commitRepository.findCommitsForVerification(
                eq(2L),
                eq(218457634L),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class)
        )).thenReturn(List.of());

        verificationService.verifyClaim(2L, 1L);

        // Standup date: Sunday, 29 November 2026.
        // Previous working day: Friday, 27 November 2026.
        // Asia/Kolkata is UTC+05:30.

        OffsetDateTime expectedFrom =
                OffsetDateTime.parse("2026-11-26T18:30:00Z");

        OffsetDateTime expectedTo =
                OffsetDateTime.parse("2026-11-27T18:30:00Z");

        verify(commitRepository).findCommitsForVerification(
                eq(2L),
                eq(218457634L),
                eq(expectedFrom),
                eq(expectedTo)
        );

        verify(pullRequestRepository).findPullRequestsForVerification(
                eq(2L),
                eq(218457634L),
                eq(expectedFrom),
                eq(expectedTo)
        );

        verify(reviewRepository).findReviewsForVerification(
                eq(2L),
                eq(218457634L),
                eq(expectedFrom),
                eq(expectedTo)
        );
    }

    @Test
    void shouldThrowExceptionWhenStandupDoesNotExist() {

        when(standupRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> verificationService.verifyClaim(2L, 999L)
        );

        verify(memberRepository, never())
                .findByIdAndTeamId(anyLong(), anyLong());

        verify(commitRepository, never())
                .findCommitsForVerification(
                        anyLong(),
                        anyLong(),
                        any(OffsetDateTime.class),
                        any(OffsetDateTime.class)
                );

        verify(pullRequestRepository, never())
                .findPullRequestsForVerification(
                        anyLong(),
                        anyLong(),
                        any(OffsetDateTime.class),
                        any(OffsetDateTime.class)
                );
    }
    @Test
void shouldReturnSupportedWhenPullRequestTitleMatchesClaim() {

    standup.setYesterday("Database migration");

    GitHubPullRequest pr =
            createPullRequest("Database migration implementation");

    when(pullRequestRepository.findPullRequestsForVerification(
            eq(2L),
            eq(218457634L),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of(pr));

    when(commitRepository.findCommitsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of());

    GitHubClaimVerificationResponse response =
            verificationService.verifyClaim(2L, 1L);

    assertEquals("SUPPORTED", response.status());
    assertEquals(1, response.evidenceCount());

    assertTrue(
            response.matchingTerms().contains("database")
    );

    assertTrue(
            response.matchingTerms().contains("migration")
    );

    assertEquals(1, response.pullRequestEvidence().size());
    assertTrue(response.evidence().isEmpty());
}
@Test
void shouldReturnSupportedWhenReviewExistsForReviewClaim() {

    standup.setYesterday("Reviewed database migration");

    GitHubPullRequest pr =
            createPullRequest("Database migration");

    GitHubReview review = createReview(pr);

    when(commitRepository.findCommitsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of());

    when(pullRequestRepository.findPullRequestsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of());

    when(reviewRepository.findReviewsForVerification(
            eq(2L),
            eq(218457634L),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of(review));

    GitHubClaimVerificationResponse response =
            verificationService.verifyClaim(2L, 1L);

    assertEquals("SUPPORTED", response.status());
    assertEquals(1, response.evidenceCount());
    assertEquals(1, response.reviewEvidence().size());

    assertEquals(
            "COMMENTED",
            response.reviewEvidence().get(0).state()
    );

    assertTrue(response.evidence().isEmpty());
    assertTrue(response.pullRequestEvidence().isEmpty());
}
@Test
void shouldNotUseReviewAsEvidenceForImplementationClaim() {

    standup.setYesterday("Implemented database migration");

    GitHubPullRequest pr =
            createPullRequest("Database migration");

    GitHubReview review = createReview(pr);

    when(commitRepository.findCommitsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of());

    when(pullRequestRepository.findPullRequestsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of());

    when(reviewRepository.findReviewsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of(review));

    GitHubClaimVerificationResponse response =
            verificationService.verifyClaim(2L, 1L);

    assertEquals("NO_MATCHING_EVIDENCE", response.status());
    assertEquals(0, response.evidenceCount());

    assertTrue(response.reviewEvidence().isEmpty());
    assertTrue(response.evidence().isEmpty());
    assertTrue(response.pullRequestEvidence().isEmpty());
}
@Test
void shouldReturnNeedsReviewWhenClaimIsEmpty() {
    standup.setYesterday("");

    GitHubClaimVerificationResponse response =
            verificationService.verifyClaim(2L, 1L);

    assertEquals("NEEDS_REVIEW", response.status());
    assertEquals(0, response.evidenceCount());

    verifyNoInteractions(commitRepository);
    verifyNoInteractions(pullRequestRepository);
    verifyNoInteractions(reviewRepository);
}
@Test
void shouldReturnNeedsReviewWhenClaimHasInsufficientKeywords() {
    standup.setYesterday("Fixed it");

    GitHubClaimVerificationResponse response =
            verificationService.verifyClaim(2L, 1L);

    assertEquals("NEEDS_REVIEW", response.status());
    assertEquals(0, response.evidenceCount());

    verifyNoInteractions(commitRepository);
    verifyNoInteractions(pullRequestRepository);
    verifyNoInteractions(reviewRepository);
}
@Test
void shouldUseFridayAsPreviousWorkingDayForMondayStandup() {
    standup.setStandupDate(LocalDate.of(2026, 11, 30));

    OffsetDateTime expectedFrom =
            OffsetDateTime.parse("2026-11-26T18:30:00Z");

    OffsetDateTime expectedTo =
            OffsetDateTime.parse("2026-11-27T18:30:00Z");

    verificationService.verifyClaim(2L, 1L);

    verify(commitRepository).findCommitsForVerification(
            eq(2L),
            eq(218457634L),
            eq(expectedFrom),
            eq(expectedTo)
    );
}


@Test
void shouldVerifyDecember10GitHubCommitForDecember11Standup() {

    // A December 11 standup verifies work done on December 10.
    standup.setStandupDate(LocalDate.of(2026, 12, 11));
    standup.setYesterday("Verified GitHub push webhook");

    GitHubCommit commit =
            createCommit("test: verify GitHub push webhook");

    commit.setCommittedAt(
            OffsetDateTime.parse("2026-12-10T18:54:07+05:30")
    );

    when(commitRepository.findCommitsForVerification(
            eq(2L),
            eq(218457634L),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of(commit));

    when(pullRequestRepository.findPullRequestsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of());

    when(reviewRepository.findReviewsForVerification(
            anyLong(),
            anyLong(),
            any(OffsetDateTime.class),
            any(OffsetDateTime.class)
    )).thenReturn(List.of());

    GitHubClaimVerificationResponse response =
            verificationService.verifyClaim(2L, 1L);

    assertEquals("SUPPORTED", response.status());
    assertEquals(1, response.evidenceCount());
    assertEquals(1, response.evidence().size());

    assertTrue(response.matchingTerms().contains("github"));
    assertTrue(response.matchingTerms().contains("push"));
    assertTrue(response.matchingTerms().contains("webhook"));

    OffsetDateTime expectedFrom =
            OffsetDateTime.parse("2026-12-09T18:30:00Z");

    OffsetDateTime expectedTo =
            OffsetDateTime.parse("2026-12-10T18:30:00Z");

    verify(commitRepository).findCommitsForVerification(
            eq(2L),
            eq(218457634L),
            eq(expectedFrom),
            eq(expectedTo)
    );
}
@Test
void shouldNotSupportReviewClaimWhenReviewIsForUnrelatedPR() {

    standup.setYesterday("Reviewed database migration");

    GitHubPullRequest unrelatedPR =
            createPullRequest("Update frontend dashboard");

    GitHubReview review = createReview(unrelatedPR);

    when(commitRepository.findCommitsForVerification(
            anyLong(), anyLong(),
            any(OffsetDateTime.class), any(OffsetDateTime.class)
    )).thenReturn(List.of());

    when(pullRequestRepository.findPullRequestsForVerification(
            anyLong(), anyLong(),
            any(OffsetDateTime.class), any(OffsetDateTime.class)
    )).thenReturn(List.of());

    when(reviewRepository.findReviewsForVerification(
            anyLong(), anyLong(),
            any(OffsetDateTime.class), any(OffsetDateTime.class)
    )).thenReturn(List.of(review));

    GitHubClaimVerificationResponse response =
            verificationService.verifyClaim(2L, 1L);

    assertEquals("NO_MATCHING_EVIDENCE", response.status());
    assertEquals(0, response.evidenceCount());
    assertTrue(response.reviewEvidence().isEmpty());
}
}