
package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubPullRequest;
import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.entity.GitHubReview;
import com.example.standupbot.repository.GitHubPullRequestRepository;
import com.example.standupbot.repository.GitHubRepositoryRepository;
import com.example.standupbot.repository.GitHubReviewRepository;

import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class GitHubPullRequestSyncService {

    private final GitHubRepositoryRepository repositoryRepository;
    private final GitHubPullRequestRepository pullRequestRepository;
    private final GitHubReviewRepository reviewRepository;
    private final GitHubAppService gitHubAppService;
    private final GitHubClient gitHubClient;

    public GitHubPullRequestSyncService(
            GitHubRepositoryRepository repositoryRepository,
            GitHubPullRequestRepository pullRequestRepository,
            GitHubReviewRepository reviewRepository,
            GitHubAppService gitHubAppService,
            GitHubClient gitHubClient
    ) {
        this.repositoryRepository = repositoryRepository;
        this.pullRequestRepository = pullRequestRepository;
        this.reviewRepository = reviewRepository;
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

        int pullRequestsFetched = 0;
        int pullRequestsSaved = 0;
        int pullRequestsUpdated = 0;
        int pullRequestsSkipped = 0;

        int reviewsFetched = 0;
        int reviewsSaved = 0;
        int reviewsUpdated = 0;
        int reviewsSkipped = 0;

        for (GitHubRepository repository : repositories) {

            // 1. Generate installation token.
            String token = gitHubAppService.generateInstallationToken(
                    repository.getInstallationId()
            );

            // 2. Fetch pull requests from GitHub.
            List<GitHubClient.GitHubPullRequest> githubPullRequests =
                    gitHubClient.fetchPullRequests(
                            repository.getOwner(),
                            repository.getName(),
                            token
                    );

            pullRequestsFetched += githubPullRequests.size();

            // 3. Process each pull request.
            for (GitHubClient.GitHubPullRequest githubPR : githubPullRequests) {

                if (!isValidPullRequest(githubPR)) {
                    pullRequestsSkipped++;
                    continue;
                }

                try {
                    OffsetDateTime githubCreatedAt =
                            OffsetDateTime.parse(githubPR.createdAt());

                    OffsetDateTime githubUpdatedAt =
                            OffsetDateTime.parse(githubPR.updatedAt());

                    OffsetDateTime mergedAt =
                            githubPR.mergedAt() == null
                                    ? null
                                    : OffsetDateTime.parse(githubPR.mergedAt());

                    // 4. Find existing PR or create a new one.
                    GitHubPullRequest pullRequest =
                            pullRequestRepository
                                    .findByRepositoryIdAndGithubPrId(
                                            repository.getId(),
                                            githubPR.id()
                                    )
                                    .orElseGet(GitHubPullRequest::new);

                    boolean isNew = pullRequest.getId() == null;

                    // 5. Update PR details.
                    pullRequest.setRepository(repository);
                    pullRequest.setGithubPrId(githubPR.id());
                    pullRequest.setPrNumber(githubPR.number());
                    pullRequest.setTitle(githubPR.title());

                    if (githubPR.user() != null) {
                        pullRequest.setAuthorGithubId(githubPR.user().id());
                        pullRequest.setAuthorUsername(githubPR.user().login());
                    } else {
                        pullRequest.setAuthorGithubId(null);
                        pullRequest.setAuthorUsername(null);
                    }

                    pullRequest.setState(githubPR.state().toLowerCase());

                    // merged_at is also used as a fallback in case
                    // the API response does not include the merged field.
                    pullRequest.setMerged(
                            Boolean.TRUE.equals(githubPR.merged())
                                    || mergedAt != null
                    );

                    pullRequest.setGithubCreatedAt(githubCreatedAt);
                    pullRequest.setGithubUpdatedAt(githubUpdatedAt);
                    pullRequest.setMergedAt(mergedAt);
                    pullRequest.setPrUrl(githubPR.htmlUrl());

                    // 6. Save the PR.
                    GitHubPullRequest savedPR =
                            pullRequestRepository.save(pullRequest);

                    if (isNew) {
                        pullRequestsSaved++;
                    } else {
                        pullRequestsUpdated++;
                    }

                    // 7. Fetch and synchronize reviews for this PR.
                    List<GitHubClient.GitHubReview> githubReviews =
                            gitHubClient.fetchReviews(
                                    repository.getOwner(),
                                    repository.getName(),
                                    githubPR.number(),
                                    token
                            );

                    reviewsFetched += githubReviews.size();

                    for (GitHubClient.GitHubReview githubReview : githubReviews) {

                        if (!isValidReview(githubReview)) {
                            reviewsSkipped++;
                            continue;
                        }

                        try {
                            OffsetDateTime submittedAt =
                                    githubReview.submittedAt() == null
                                            ? null
                                            : OffsetDateTime.parse(
                                                    githubReview.submittedAt()
                                            );

                            // 8. Find existing review or create a new one.
                            GitHubReview review =
                                    reviewRepository
                                            .findByPullRequestIdAndGithubReviewId(
                                                    savedPR.getId(),
                                                    githubReview.id()
                                            )
                                            .orElseGet(GitHubReview::new);

                            boolean isNewReview = review.getId() == null;

                            review.setPullRequest(savedPR);
                            review.setGithubReviewId(githubReview.id());
                            review.setState(
                                    githubReview.state().toUpperCase()
                            );
                            review.setSubmittedAt(submittedAt);

                            if (githubReview.user() != null) {
                                review.setReviewerGithubId(
                                        githubReview.user().id()
                                );
                                review.setReviewerUsername(
                                        githubReview.user().login()
                                );
                            } else {
                                review.setReviewerGithubId(null);
                                review.setReviewerUsername(null);
                            }

                            review.setReviewUrl(githubReview.htmlUrl());

                            // 9. Save the review.
                            reviewRepository.save(review);

                            if (isNewReview) {
                                reviewsSaved++;
                            } else {
                                reviewsUpdated++;
                            }

                        } catch (RuntimeException exception) {
                            reviewsSkipped++;
                        }
                    }

                } catch (RuntimeException exception) {
                    pullRequestsSkipped++;
                }
            }

            // 10. Update repository synchronization time.
            repository.setLastSyncedAt(
                    OffsetDateTime.now(ZoneOffset.UTC)
            );

            repositoryRepository.save(repository);

            repositoriesSynced++;
        }

        return new SyncResult(
                repositoriesSynced,
                pullRequestsFetched,
                pullRequestsSaved,
                pullRequestsUpdated,
                pullRequestsSkipped,
                reviewsFetched,
                reviewsSaved,
                reviewsUpdated,
                reviewsSkipped
        );
    }

    private boolean isValidPullRequest(
            GitHubClient.GitHubPullRequest pullRequest
    ) {
        return pullRequest != null
                && pullRequest.id() != null
                && pullRequest.number() != null
                && pullRequest.number() > 0
                && pullRequest.title() != null
                && pullRequest.state() != null
                && pullRequest.createdAt() != null
                && pullRequest.updatedAt() != null
                && pullRequest.htmlUrl() != null;
    }

    private boolean isValidReview(
            GitHubClient.GitHubReview review
    ) {
        return review != null
                && review.id() != null
                && review.state() != null;
    }

    public record SyncResult(
            int repositoriesSynced,

            int pullRequestsFetched,
            int pullRequestsSaved,
            int pullRequestsUpdated,
            int pullRequestsSkipped,

            int reviewsFetched,
            int reviewsSaved,
            int reviewsUpdated,
            int reviewsSkipped
    ) {}
}
