
package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GitHubWebhookAsyncService {

    private static final Logger log =
            LoggerFactory.getLogger(GitHubWebhookAsyncService.class);

    private final GitHubCommitSyncService commitSyncService;
    private final GitHubPullRequestSyncService pullRequestSyncService;

    public GitHubWebhookAsyncService(
            GitHubCommitSyncService commitSyncService,
            GitHubPullRequestSyncService pullRequestSyncService
    ) {
        this.commitSyncService = commitSyncService;
        this.pullRequestSyncService = pullRequestSyncService;
    }

    @Async("githubWebhookExecutor")
    public void synchronize(
            String event,
            String branch,
            List<GitHubRepository> repositories
    ) {
        for (GitHubRepository repository : repositories) {
            try {
                if ("push".equals(event)) {
                    commitSyncService.syncRepositoryBranch(
                            repository, branch
                    );
                } else {
                    pullRequestSyncService.syncTeamRepositories(
                            repository.getTeam().getId()
                    );
                }
            } catch (Exception exception) {
                log.error(
                        "GitHub webhook sync failed: event={}, repository={}",
                        event,
                        repository.getFullName(),
                        exception
                );
            }
        }
    }
}
