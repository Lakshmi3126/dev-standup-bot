
package com.example.standupbot.repository;

import com.example.standupbot.entity.GitHubReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface GitHubReviewRepository
        extends JpaRepository<GitHubReview, Long> {

    // Find an existing review using its GitHub review ID.
    Optional<GitHubReview> findByPullRequestIdAndGithubReviewId(
            Long pullRequestId,
            Long githubReviewId
    );

    // Check whether a review already exists.
    boolean existsByPullRequestIdAndGithubReviewId(
            Long pullRequestId,
            Long githubReviewId
    );

    // Fetch all reviews belonging to a pull request.
    List<GitHubReview> findByPullRequestIdOrderBySubmittedAtDesc(
            Long pullRequestId
    );

    // Search reviews with optional repository and reviewer filters.
    @Query("""
        SELECT r FROM GitHubReview r
        WHERE r.pullRequest.repository.team.id = :teamId
        AND (:repositoryId IS NULL OR r.pullRequest.repository.id = :repositoryId)
        AND (:reviewerGithubId IS NULL OR r.reviewerGithubId = :reviewerGithubId)
        AND r.submittedAt >= :from
        AND r.submittedAt <= :to
        ORDER BY r.submittedAt DESC
        """)
    Page<GitHubReview> searchActivity(
            @Param("teamId") Long teamId,
            @Param("repositoryId") Long repositoryId,
            @Param("reviewerGithubId") Long reviewerGithubId,
            @Param("from") OffsetDateTime from,
            @Param("to") OffsetDateTime to,
            Pageable pageable
    );

    @Query("""
    SELECT r FROM GitHubReview r
    WHERE r.pullRequest.repository.team.id = :teamId
    AND r.reviewerGithubId = :githubUserId
    AND r.submittedAt >= :from
    AND r.submittedAt < :to
    ORDER BY r.submittedAt DESC
    """)
List<GitHubReview> findReviewsForVerification(
        @Param("teamId") Long teamId,
        @Param("githubUserId") Long githubUserId,
        @Param("from") OffsetDateTime from,
        @Param("to") OffsetDateTime to
);
}
