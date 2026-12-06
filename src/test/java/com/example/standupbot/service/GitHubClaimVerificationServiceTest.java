
package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubClaimVerificationResponse;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.entity.GitHubCommit;
import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.Standup;
import com.example.standupbot.entity.Team;
import com.example.standupbot.repository.GitHubCommitRepository;
import com.example.standupbot.repository.MemberRepository;
import com.example.standupbot.repository.StandupRepository;
import com.example.standupbot.repository.TeamRepository;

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

    verify(commitRepository).findCommitsForVerification(
            eq(2L),
            eq(218457634L),
            eq(OffsetDateTime.parse("2026-11-27T18:30:00Z")),
            eq(OffsetDateTime.parse("2026-11-28T18:30:00Z"))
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
}

}

