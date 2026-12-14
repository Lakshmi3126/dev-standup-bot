
package com.example.standupbot.dto;

import com.example.standupbot.entity.GitHubRepository;

import java.time.OffsetDateTime;

public record GitHubRepositoryResponse(
        Long id,
        Long teamId,
        Long githubRepoId,
        String owner,
        String name,
        String fullName,
        boolean active,
        OffsetDateTime lastSyncedAt,
        OffsetDateTime createdAt
) {

    public static GitHubRepositoryResponse from(
            GitHubRepository repository
    ) {
        return new GitHubRepositoryResponse(
                repository.getId(),
                repository.getTeam().getId(),
                repository.getGithubRepoId(),
                repository.getOwner(),
                repository.getName(),
                repository.getFullName(),
                repository.isActive(),
                repository.getLastSyncedAt(),
                repository.getCreatedAt()
        );
    }
}
