package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubCommit;
import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.repository.GitHubCommitRepository;
import com.example.standupbot.repository.GitHubRepositoryRepository;

import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class GitHubCommitSyncService {

    private final GitHubRepositoryRepository repositoryRepository;
    private final GitHubCommitRepository commitRepository;
    private final GitHubAppService gitHubAppService;
    private final GitHubClient gitHubClient;

    public GitHubCommitSyncService(
            GitHubRepositoryRepository repositoryRepository,
            GitHubCommitRepository commitRepository,
            GitHubAppService gitHubAppService,
            GitHubClient gitHubClient
    ) {
        this.repositoryRepository = repositoryRepository;
        this.commitRepository = commitRepository;
        this.gitHubAppService = gitHubAppService;
        this.gitHubClient = gitHubClient;
    }

    public SyncResult syncTeamRepositories(Long teamId) {

        if (teamId == null || teamId <= 0) {
            throw new IllegalArgumentException("Invalid team ID");
        }

        List<GitHubRepository> repositories =
                repositoryRepository.findByTeamIdAndActiveTrue(teamId);

        int repositoriesSynced = 0;
        int commitsFetched = 0;
        int commitsSaved = 0;
        int commitsSkipped = 0;

        for (GitHubRepository repository : repositories) {

            // Generate an installation token.
            String token = gitHubAppService.generateInstallationToken(
                    repository.getInstallationId()
            );

            // Fetch commits from GitHub.
            List<GitHubClient.GitHubCommit> githubCommits =
                    gitHubClient.fetchCommits(
                            repository.getOwner(),
                            repository.getName(),
                            token
                    );

            commitsFetched += githubCommits.size();

            List<GitHubCommit> newCommits = new ArrayList<>();

            for (GitHubClient.GitHubCommit githubCommit : githubCommits) {

                if (githubCommit.sha() == null
                        || githubCommit.commit() == null
                        || githubCommit.commit().author() == null
                        || githubCommit.commit().author().date() == null
                        || githubCommit.htmlUrl() == null) {

                    commitsSkipped++;
                    continue;
                }

                // Avoid storing duplicate commits.
                boolean alreadyExists =
                        commitRepository.existsByRepositoryIdAndCommitSha(
                                repository.getId(),
                                githubCommit.sha()
                        );

                if (alreadyExists) {
                    commitsSkipped++;
                    continue;
                }

                GitHubCommit commit = new GitHubCommit();

                commit.setRepository(repository);
                commit.setCommitSha(githubCommit.sha());

                // GitHub account details.
                if (githubCommit.author() != null) {
                    commit.setAuthorGithubId(githubCommit.author().id());
                    commit.setAuthorUsername(githubCommit.author().login());
                }

                // Git commit metadata.
                commit.setAuthorName(
                        githubCommit.commit().author().name()
                );

                commit.setMessage(
                        githubCommit.commit().message() == null
                                ? "(no commit message)"
                                : githubCommit.commit().message()
                );

                commit.setCommittedAt(
                        OffsetDateTime.parse(
                                githubCommit.commit().author().date()
                        )
                );

                commit.setCommitUrl(githubCommit.htmlUrl());

                newCommits.add(commit);
            }

            // Save all new commits for this repository.
            if (!newCommits.isEmpty()) {
                commitRepository.saveAll(newCommits);
                commitsSaved += newCommits.size();
            }

            // Update the last synchronization time.
            repository.setLastSyncedAt(OffsetDateTime.now());
            repositoryRepository.save(repository);

            repositoriesSynced++;
        }

        return new SyncResult(
                repositoriesSynced,
                commitsFetched,
                commitsSaved,
                commitsSkipped
        );
    }

    public record SyncResult(
            int repositoriesSynced,
            int commitsFetched,
            int commitsSaved,
            int commitsSkipped
    ) {}
}