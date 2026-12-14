
package com.example.standupbot.scheduler;

import com.example.standupbot.entity.Team;
import com.example.standupbot.repository.TeamRepository;
import com.example.standupbot.service.GitHubCommitSyncService;
import com.example.standupbot.service.GitHubPullRequestSyncService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GitHubSyncScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(GitHubSyncScheduler.class);

    private final TeamRepository teamRepository;
    private final GitHubCommitSyncService commitSyncService;
    private final GitHubPullRequestSyncService pullRequestSyncService;

    public GitHubSyncScheduler(
            TeamRepository teamRepository,
            GitHubCommitSyncService commitSyncService,
            GitHubPullRequestSyncService pullRequestSyncService
    ) {
        this.teamRepository = teamRepository;
        this.commitSyncService = commitSyncService;
        this.pullRequestSyncService = pullRequestSyncService;
    }

    /*
     * Automatically synchronize GitHub activity every 15 minutes.
     *
     * fixedDelay means the next execution starts 15 minutes
     * after the previous execution finishes.
     */
    @Scheduled(
            fixedDelayString = "${github.sync.fixed-delay-ms:900000}",
            initialDelayString = "${github.sync.initial-delay-ms:30000}"
    )
    public void syncGitHubActivity() {

        log.info("GitHub automatic synchronization started");

        List<Team> teams = teamRepository.findByActiveTrue();

        if (teams.isEmpty()) {
            log.info("No active teams found for GitHub synchronization");
            return;
        }

        for (Team team : teams) {

            Long teamId = team.getId();

            log.info(
                    "Starting GitHub synchronization for team {}",
                    teamId
            );

            // Synchronize commits independently.
            try {
                GitHubCommitSyncService.SyncResult commitResult =
                        commitSyncService.syncTeamRepositories(teamId);

                log.info(
                        "GitHub commit sync completed for team {}: "
                                + "repositories={}, fetched={}, saved={}, skipped={}",
                        teamId,
                        commitResult.repositoriesSynced(),
                        commitResult.commitsFetched(),
                        commitResult.commitsSaved(),
                        commitResult.commitsSkipped()
                );

            } catch (Exception exception) {
                log.error(
                        "GitHub commit synchronization failed for team {}",
                        teamId,
                        exception
                );
            }

            // Synchronize PRs and reviews independently.
            try {
                GitHubPullRequestSyncService.SyncResult prResult =
                        pullRequestSyncService.syncTeamRepositories(teamId);

                log.info(
                        "GitHub PR/review sync completed for team {}: "
                                + "repositories={}, PRs fetched={}, saved={}, "
                                + "updated={}, skipped={}, reviews fetched={}, "
                                + "saved={}, updated={}, skipped={}",
                        teamId,
                        prResult.repositoriesSynced(),
                        prResult.pullRequestsFetched(),
                        prResult.pullRequestsSaved(),
                        prResult.pullRequestsUpdated(),
                        prResult.pullRequestsSkipped(),
                        prResult.reviewsFetched(),
                        prResult.reviewsSaved(),
                        prResult.reviewsUpdated(),
                        prResult.reviewsSkipped()
                );

            } catch (Exception exception) {
                log.error(
                        "GitHub PR/review synchronization failed for team {}",
                        teamId,
                        exception
                );
            }
        }

        log.info("GitHub automatic synchronization finished");
    }
}
