package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubActivityResponse;
import com.example.standupbot.entity.GitHubCommit;
import com.example.standupbot.entity.Member;
import com.example.standupbot.repository.GitHubCommitRepository;
import com.example.standupbot.repository.MemberRepository;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class GitHubActivityService {

    private final GitHubCommitRepository commitRepository;
    private final MemberRepository memberRepository;

    public GitHubActivityService(
            GitHubCommitRepository commitRepository,
            MemberRepository memberRepository
    ) {
        this.commitRepository = commitRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional(readOnly = true)
    public Page<GitHubActivityResponse> getActivity(
            Long teamId,
            Long memberId,
            Long repositoryId,
            OffsetDateTime from,
            OffsetDateTime to,
            Pageable pageable
    ) {
        if (teamId == null || teamId <= 0) {
            throw new IllegalArgumentException("Invalid team ID");
        }

        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid date range");
        }

        Long authorGithubId = null;

        if (memberId != null) {
            Member member = memberRepository
                    .findByIdAndTeamId(memberId, teamId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Member does not belong to this team"
                            )
                    );

            authorGithubId = member.getGithubUserId();

            // Member has not linked a GitHub account.
            if (authorGithubId == null) {
                return Page.empty(pageable);
            }
        }

        Page<GitHubCommit> commits =
                commitRepository.searchActivity(
                        teamId,
                        repositoryId,
                        authorGithubId,
                        from,
                        to,
                        pageable
                );

        Map<Long, Long> memberIdsByGithubId =
                memberRepository.findByTeamId(teamId)
                        .stream()
                        .filter(member -> member.getGithubUserId() != null)
                        .collect(Collectors.toMap(
                                Member::getGithubUserId,
                                Member::getId,
                                (first, second) -> first
                        ));

        return commits.map(commit -> {
            Long mappedMemberId = commit.getAuthorGithubId() == null
                    ? null
                    : memberIdsByGithubId.get(
                            commit.getAuthorGithubId()
                    );

            return GitHubActivityResponse.from(
                    commit,
                    mappedMemberId
            );
        });
    }
}