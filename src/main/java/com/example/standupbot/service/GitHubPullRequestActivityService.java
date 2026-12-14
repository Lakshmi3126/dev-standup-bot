package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubPullRequestResponse;
import com.example.standupbot.entity.GitHubPullRequest;
import com.example.standupbot.entity.Member;
import com.example.standupbot.repository.GitHubPullRequestRepository;
import com.example.standupbot.repository.MemberRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class GitHubPullRequestActivityService {

    private final GitHubPullRequestRepository pullRequestRepository;
    private final MemberRepository memberRepository;

    public GitHubPullRequestActivityService(
            GitHubPullRequestRepository pullRequestRepository,
            MemberRepository memberRepository
    ) {
        this.pullRequestRepository = pullRequestRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional(readOnly = true)
    public Page<GitHubPullRequestResponse> getPullRequests(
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
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Member does not belong to this team"
                    ));

            authorGithubId = member.getGithubUserId();

            if (authorGithubId == null) {
                return Page.empty(pageable);
            }
        }

        Page<GitHubPullRequest> pullRequests =
                pullRequestRepository.searchActivity(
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

        return pullRequests.map(pullRequest -> {
            Long mappedMemberId =
                    pullRequest.getAuthorGithubId() == null
                            ? null
                            : memberIdsByGithubId.get(
                                    pullRequest.getAuthorGithubId()
                            );

            return GitHubPullRequestResponse.from(
                    pullRequest,
                    mappedMemberId
            );
        });
    }
}