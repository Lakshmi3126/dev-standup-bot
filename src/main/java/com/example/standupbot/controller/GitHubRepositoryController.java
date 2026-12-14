
package com.example.standupbot.controller;

import com.example.standupbot.dto.GitHubRepositoryConnectRequest;
import com.example.standupbot.dto.GitHubRepositoryResponse;
import com.example.standupbot.service.GitHubRepositoryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teams/{teamId}/github/repositories")
public class GitHubRepositoryController {

    private final GitHubRepositoryService service;

    public GitHubRepositoryController(
            GitHubRepositoryService service
    ) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<GitHubRepositoryResponse> connectRepository(
            @PathVariable Long teamId,
            @Valid @RequestBody GitHubRepositoryConnectRequest request
    ) {
        GitHubRepositoryResponse response =
                service.connectRepository(teamId, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping
    public ResponseEntity<List<GitHubRepositoryResponse>> getRepositories(
            @PathVariable Long teamId
    ) {
        return ResponseEntity.ok(
                service.getRepositories(teamId)
        );
    }

    @DeleteMapping("/{repoId}")
    public ResponseEntity<Void> disconnectRepository(
            @PathVariable Long teamId,
            @PathVariable Long repoId
    ) {
        service.disconnectRepository(teamId, repoId);

        return ResponseEntity.noContent().build();
    }
}