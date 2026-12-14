
package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubCommit;
import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.repository.GitHubCommitRepository;
import com.example.standupbot.repository.GitHubRepositoryRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class GitHubCommitSyncService {

    private static final Logger log =
            LoggerFactory.getLogger(GitHubCommitSyncService.class);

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

    // Sync commits from the default branch for all team repositories.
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

            String token = gitHubAppService.generateInstallationToken(
                    repository.getInstallationId()
            );

            List<GitHubClient.GitHubCommit> githubCommits =
                    gitHubClient.fetchCommits(
                            repository.getOwner(),
                            repository.getName(),
                            token
                    );

            commitsFetched += githubCommits.size();

            List<GitHubCommit> newCommits = new ArrayList<>();

            for (GitHubClient.GitHubCommit githubCommit : githubCommits) {

                if (!isValidCommit(githubCommit)) {
                    commitsSkipped++;
                    continue;
                }

                boolean alreadyExists =
                        commitRepository.existsByRepositoryIdAndCommitSha(
                                repository.getId(),
                                githubCommit.sha()
                        );

                if (alreadyExists) {
                    commitsSkipped++;
                    continue;
                }

                newCommits.add(mapCommit(githubCommit, repository));
            }

            if (!newCommits.isEmpty()) {
                commitRepository.saveAll(newCommits);
                commitsSaved += newCommits.size();
            }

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

    // Sync commits from the branch that triggered the push webhook.
    public SyncResult syncRepositoryBranch(
            GitHubRepository repository,
            String branch
    ) {
        if (repository == null || branch == null || branch.isBlank()) {
            throw new IllegalArgumentException(
                    "Repository and branch are required"
            );
        }

        String token = gitHubAppService.generateInstallationToken(
                repository.getInstallationId()
        );

        // IMPORTANT: Pass branch to the four-argument overload.
        List<GitHubClient.GitHubCommit> githubCommits =
                gitHubClient.fetchCommits(
                        repository.getOwner(),
                        repository.getName(),
                        branch,
                        token
                );

        log.info(
                "Branch sync: repository={}, branch={}, fetched={}",
                repository.getFullName(),
                branch,
                githubCommits.size()
        );

        int saved = 0;
        int skipped = 0;

        List<GitHubCommit> newCommits = new ArrayList<>();

        for (GitHubClient.GitHubCommit githubCommit : githubCommits) {

            if (!isValidCommit(githubCommit)) {
                skipped++;
                continue;
            }

            boolean alreadyExists =
                    commitRepository.existsByRepositoryIdAndCommitSha(
                            repository.getId(),
                            githubCommit.sha()
                    );

            if (alreadyExists) {
                skipped++;
                continue;
            }

            newCommits.add(mapCommit(githubCommit, repository));
        }

        if (!newCommits.isEmpty()) {
            commitRepository.saveAll(newCommits);
            saved = newCommits.size();
        }

        repository.setLastSyncedAt(OffsetDateTime.now());
        repositoryRepository.save(repository);

        log.info(
                "Branch sync: saved={}, skipped={}, branch={}",
                saved,
                skipped,
                branch
        );

        return new SyncResult(
                1,
                githubCommits.size(),
                saved,
                skipped
        );
    }

    private boolean isValidCommit(GitHubClient.GitHubCommit githubCommit) {
        return githubCommit != null
                && githubCommit.sha() != null
                && githubCommit.commit() != null
                && githubCommit.commit().author() != null
                && githubCommit.commit().author().date() != null
                && githubCommit.htmlUrl() != null;
    }

    private GitHubCommit mapCommit(
            GitHubClient.GitHubCommit githubCommit,
            GitHubRepository repository
    ) {
        GitHubCommit commit = new GitHubCommit();

        commit.setRepository(repository);
        commit.setCommitSha(githubCommit.sha());

        if (githubCommit.author() != null) {
            commit.setAuthorGithubId(githubCommit.author().id());
            commit.setAuthorUsername(githubCommit.author().login());
        }

        commit.setAuthorName(githubCommit.commit().author().name());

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

        return commit;
    }

    public record SyncResult(
            int repositoriesSynced,
            int commitsFetched,
            int commitsSaved,
            int commitsSkipped
    ) {}
}
