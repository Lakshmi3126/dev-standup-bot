package com.example.standupbot.repository;

import com.example.standupbot.entity.GitHubCommit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.time.OffsetDateTime;

import java.time.OffsetDateTime;

public interface GitHubCommitRepository
        extends JpaRepository<GitHubCommit, Long> {

    boolean existsByRepositoryIdAndCommitSha(
            Long repositoryId,
            String commitSha
    );

    @Query("""
        SELECT c FROM GitHubCommit c
        WHERE c.repository.team.id = :teamId
        AND (:repositoryId IS NULL OR c.repository.id = :repositoryId)
        AND (:authorGithubId IS NULL OR c.authorGithubId = :authorGithubId)
        AND c.committedAt >= :from
        AND c.committedAt <= :to
        """)
    Page<GitHubCommit> searchActivity(
            @Param("teamId") Long teamId,
            @Param("repositoryId") Long repositoryId,
            @Param("authorGithubId") Long authorGithubId,
            @Param("from") OffsetDateTime from,
            @Param("to") OffsetDateTime to,
            Pageable pageable
    );

    List<GitHubCommit> findByRepositoryTeamIdAndAuthorGithubIdAndCommittedAtBetweenOrderByCommittedAtDesc(
            Long teamId,
            Long authorGithubId,
            OffsetDateTime from,
            OffsetDateTime to
    );
    @Query("""
    SELECT c FROM GitHubCommit c
    WHERE c.repository.team.id = :teamId
    AND c.authorGithubId = :authorGithubId
    AND c.committedAt >= :from
    AND c.committedAt < :to
    ORDER BY c.committedAt DESC
    """)
List<GitHubCommit> findCommitsForVerification(
        @Param("teamId") Long teamId,
        @Param("authorGithubId") Long authorGithubId,
        @Param("from") OffsetDateTime from,
        @Param("to") OffsetDateTime to
);
}