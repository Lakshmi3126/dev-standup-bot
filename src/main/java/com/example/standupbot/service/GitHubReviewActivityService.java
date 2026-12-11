package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubReviewResponse;
import com.example.standupbot.entity.GitHubReview;
import com.example.standupbot.entity.Member;
import com.example.standupbot.repository.GitHubReviewRepository;
import com.example.standupbot.repository.MemberRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class GitHubReviewActivityService {

    private final GitHubReviewRepository reviewRepository;
    private final MemberRepository memberRepository;

    public GitHubReviewActivityService(
            GitHubReviewRepository reviewRepository,
            MemberRepository memberRepository
    ) {
        this.reviewRepository = reviewRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional(readOnly = true)
    public Page<GitHubReviewResponse> getReviews(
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

        Long reviewerGithubId = null;

        if (memberId != null) {
            Member member = memberRepository
                    .findByIdAndTeamId(memberId, teamId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Member does not belong to this team"
                    ));

            reviewerGithubId = member.getGithubUserId();

            if (reviewerGithubId == null) {
                return Page.empty(pageable);
            }
        }

        Page<GitHubReview> reviews = reviewRepository.searchActivity(
                teamId,
                repositoryId,
                reviewerGithubId,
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

        return reviews.map(review -> {
            Long mappedMemberId =
                    review.getReviewerGithubId() == null
                            ? null
                            : memberIdsByGithubId.get(
                                    review.getReviewerGithubId()
                            );

            return GitHubReviewResponse.from(review, mappedMemberId);
        });
    }
}