
package com.example.standupbot.controller;

import com.example.standupbot.service.GitHubPullRequestSyncService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teams/{teamId}/github/pull-requests")
public class GitHubPullRequestSyncController {

    private final GitHubPullRequestSyncService syncService;

    public GitHubPullRequestSyncController(
            GitHubPullRequestSyncService syncService
    ) {
        this.syncService = syncService;
    }

    @PostMapping("/sync")
    public ResponseEntity<GitHubPullRequestSyncService.SyncResult> syncPullRequests(
            @PathVariable Long teamId
    ) {
        GitHubPullRequestSyncService.SyncResult result =
                syncService.syncTeamRepositories(teamId);

        return ResponseEntity.ok(result);
    }
}
