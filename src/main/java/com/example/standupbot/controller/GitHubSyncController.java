package com.example.standupbot.controller;

import com.example.standupbot.service.GitHubCommitSyncService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teams/{teamId}/github")
public class GitHubSyncController {

    private final GitHubCommitSyncService commitSyncService;

    public GitHubSyncController(
            GitHubCommitSyncService commitSyncService
    ) {
        this.commitSyncService = commitSyncService;
    }

    @PostMapping("/sync")
    public ResponseEntity<GitHubCommitSyncService.SyncResult> syncCommits(
            @PathVariable Long teamId
    ) {
        GitHubCommitSyncService.SyncResult result =
                commitSyncService.syncTeamRepositories(teamId);

        return ResponseEntity.ok(result);
    }
}