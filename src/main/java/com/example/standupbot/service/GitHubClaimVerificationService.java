
package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubClaimVerificationResponse;
import com.example.standupbot.entity.GitHubCommit;
import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.Standup;
import com.example.standupbot.entity.Team;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.repository.GitHubCommitRepository;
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

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "and", "or", "to", "of", "in",
            "on", "for", "with", "from", "by", "is", "was",
            "were", "been", "being", "i", "we", "my", "our",
            "this", "that", "it", "worked", "work", "working",
            "completed", "implemented", "fixed", "done"
    );

    private static final Pattern NON_ALPHANUMERIC =
            Pattern.compile("[^a-z0-9]+");

    public GitHubClaimVerificationService(
            StandupRepository standupRepository,
            TeamRepository teamRepository,
            MemberRepository memberRepository,
            GitHubCommitRepository commitRepository
    ) {
        this.standupRepository = standupRepository;
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.commitRepository = commitRepository;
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
            return response(
                    standup,
                    "NEEDS_REVIEW",
                    0,
                    List.of(),
                    "The yesterday claim is empty.",
                    List.of()
            );
        }

        if (member.getGithubUserId() == null) {
            return response(
                    standup,
                    "NEEDS_REVIEW",
                    0,
                    List.of(),
                    "This member does not have a mapped GitHub account.",
                    List.of()
            );
        }

        Set<String> claimTerms = extractTerms(claim);

        if (claimTerms.size() < 2) {
            return response(
                    standup,
                    "NEEDS_REVIEW",
                    0,
                    List.of(),
                    "The claim does not contain enough specific keywords to compare.",
                    List.of()
            );
        }

        // The yesterday claim refers to the calendar day before submission.
        LocalDate workDate = standup.getStandupDate().minusDays(1);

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

        List<GitHubCommit> commits =
                commitRepository.findCommitsForVerification(
                        teamId,
                        member.getGithubUserId(),
                        from,
                        to
                );

        if (commits.isEmpty()) {
            return response(
                    standup,
                    "NO_MATCHING_EVIDENCE",
                    0,
                    List.of(),
                    "No GitHub commits were found for this member on the claimed work date. This does not prove that the work was not completed.",
                    List.of()
            );
        }

        Set<String> matchingTerms = new HashSet<>();

        for (GitHubCommit commit : commits) {
            Set<String> commitTerms = extractTerms(commit.getMessage());

            for (String term : claimTerms) {
                if (commitTerms.contains(term)) {
                    matchingTerms.add(term);
                }
            }
        }

        List<GitHubCommit> matchingCommits = commits.stream()
        .filter(commit -> {
            Set<String> terms = extractTerms(commit.getMessage());
            return terms.stream().anyMatch(claimTerms::contains);
        })
        .toList();

        double matchRatio =
                (double) matchingTerms.size() / claimTerms.size();

        String status;
        String explanation;

        if (matchingTerms.size() >= 2 && matchRatio >= 0.60) {
            status = "SUPPORTED";
            explanation = "Multiple claim keywords match the member's GitHub commit messages.";
        } else if (!matchingTerms.isEmpty()) {
            status = "PARTIALLY_SUPPORTED";
            explanation = "Some claim keywords match GitHub commit messages, but the evidence is incomplete.";
        } else {
            status = "NO_MATCHING_EVIDENCE";
            explanation = "GitHub commits were found, but their messages did not match the claim keywords.";
        }

        List<GitHubClaimVerificationResponse.CommitEvidence> evidence =
                matchingCommits.stream()
                        .map(commit ->
                                new GitHubClaimVerificationResponse.CommitEvidence(
                                        commit.getCommitSha(),
                                        commit.getMessage(),
                                        commit.getCommitUrl(),
                                        commit.getCommittedAt()
                                ))
                        .toList();

        return response(
                standup,
                status,
                evidence.size(),
                matchingTerms.stream().sorted().toList(),
                explanation,
                evidence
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

    private GitHubClaimVerificationResponse response(
            Standup standup,
            String status,
            int evidenceCount,
            List<String> matchingTerms,
            String explanation,
            List<GitHubClaimVerificationResponse.CommitEvidence> evidence
    ) {
        return new GitHubClaimVerificationResponse(
                standup.getId(),
                standup.getTeamId(),
                standup.getMemberId(),
                standup.getStandupDate(),
                standup.getYesterday(),
                status,
                evidenceCount,
                matchingTerms,
                explanation,
                evidence
        );
    }
}
