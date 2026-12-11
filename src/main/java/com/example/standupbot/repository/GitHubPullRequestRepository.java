
package com.example.standupbot.repository;

import com.example.standupbot.entity.GitHubPullRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.OffsetDateTime;
import java.util.List;

import java.util.Optional;

public interface GitHubPullRequestRepository
        extends JpaRepository<GitHubPullRequest, Long> {

    // Find an existing PR using its GitHub ID.
    Optional<GitHubPullRequest> findByRepositoryIdAndGithubPrId(
            Long repositoryId,
            Long githubPrId
    );

    // Check whether a PR already exists.
    boolean existsByRepositoryIdAndGithubPrId(
            Long repositoryId,
            Long githubPrId
    );

    // Fetch all PRs belonging to a team.
    List<GitHubPullRequest> findByRepositoryTeamIdOrderByGithubCreatedAtDesc(
            Long teamId
    );

    // Search PR activity with optional repository and author filters.
    @Query("""
        SELECT p FROM GitHubPullRequest p
        WHERE p.repository.team.id = :teamId
        AND (:repositoryId IS NULL OR p.repository.id = :repositoryId)
        AND (:authorGithubId IS NULL OR p.authorGithubId = :authorGithubId)
        AND p.githubCreatedAt >= :from
        AND p.githubCreatedAt <= :to
        ORDER BY p.githubCreatedAt DESC
        """)
    Page<GitHubPullRequest> searchActivity(
            @Param("teamId") Long teamId,
            @Param("repositoryId") Long repositoryId,
            @Param("authorGithubId") Long authorGithubId,
            @Param("from") OffsetDateTime from,
            @Param("to") OffsetDateTime to,
            Pageable pageable
    );

    @Query("""
    SELECT p FROM GitHubPullRequest p
    WHERE p.repository.team.id = :teamId
    AND p.authorGithubId = :githubUserId
    AND p.githubCreatedAt >= :from
    AND p.githubCreatedAt < :to
    ORDER BY p.githubCreatedAt DESC
    """)
List<GitHubPullRequest> findPullRequestsForVerification(
        @Param("teamId") Long teamId,
        @Param("githubUserId") Long githubUserId,
        @Param("from") OffsetDateTime from,
        @Param("to") OffsetDateTime to
);
}
