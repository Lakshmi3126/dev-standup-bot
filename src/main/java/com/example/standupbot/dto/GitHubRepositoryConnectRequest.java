
package com.example.standupbot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GitHubRepositoryConnectRequest(

        @NotNull(message = "Installation ID is required")
        @Positive(message = "Installation ID must be positive")
        Long installationId,

        @NotNull(message = "GitHub repository ID is required")
        @Positive(message = "GitHub repository ID must be positive")
        Long githubRepoId

) {
}
