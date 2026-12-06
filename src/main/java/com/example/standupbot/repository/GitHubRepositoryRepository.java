
package com.example.standupbot.repository;

import com.example.standupbot.entity.GitHubRepository;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GitHubRepositoryRepository
        extends JpaRepository<GitHubRepository, Long> {

    List<GitHubRepository> findByTeamIdAndActiveTrue(Long teamId);

    Optional<GitHubRepository> findByIdAndTeamId(
            Long id,
            Long teamId
    );

    boolean existsByTeamIdAndGithubRepoId(
            Long teamId,
            Long githubRepoId
    );
}
