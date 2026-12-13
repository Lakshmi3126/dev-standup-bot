
package com.example.standupbot.service;

import com.example.standupbot.entity.GitHubPullRequest;
import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.entity.GitHubReview;
import com.example.standupbot.repository.GitHubPullRequestRepository;
import com.example.standupbot.repository.GitHubRepositoryRepository;
import com.example.standupbot.repository.GitHubReviewRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GitHubPullRequestSyncServiceTest {

    @Mock
    private GitHubRepositoryRepository repositoryRepository;

    @Mock
    private GitHubPullRequestRepository pullRequestRepository;

    @Mock
    private GitHubReviewRepository reviewRepository;

    @Mock
    private GitHubAppService gitHubAppService;

    @Mock
    private GitHubClient gitHubClient;

    private GitHubPullRequestSyncService syncService;

    private GitHubRepository repository;

    @BeforeEach
    void setUp() {
        syncService = new GitHubPullRequestSyncService(
                repositoryRepository,
                pullRequestRepository,
                reviewRepository,
                gitHubAppService,
                gitHubClient
        );

        repository = new GitHubRepository();

        ReflectionTestUtils.setField(repository, "id", 1L);

        repository.setInstallationId(12345L);
        repository.setOwner("test-owner");
        repository.setName("test-repo");
    }

    @Test
    void shouldSaveNewPullRequestAndReview() {

        // Arrange
        GitHubClient.GitHubPullRequest githubPR =
                new GitHubClient.GitHubPullRequest(
                        1001L,
                        12,
                        "Add login API",
                        "open",
                        false,
                        "2026-12-01T10:00:00Z",
                        "2026-12-02T10:00:00Z",
                        null,
                        "https://github.com/test-owner/test-repo/pull/12",
                        new GitHubClient.GitHubUser(101L, "developer1")
                );

        GitHubClient.GitHubReview githubReview =
                new GitHubClient.GitHubReview(
                        501L,
                        "APPROVED",
                        "2026-12-02T12:00:00Z",
                        "https://github.com/test-owner/test-repo/pull/12#pullrequestreview-501",
                        new GitHubClient.GitHubUser(102L, "reviewer1")
                );

        when(repositoryRepository.findByTeamIdAndActiveTrue(1L))
                .thenReturn(List.of(repository));

        when(gitHubAppService.generateInstallationToken(12345L))
                .thenReturn("test-token");

        when(gitHubClient.fetchPullRequests(
                "test-owner", "test-repo", "test-token"
        )).thenReturn(List.of(githubPR));

        when(pullRequestRepository.findByRepositoryIdAndGithubPrId(
                1L, 1001L
        )).thenReturn(Optional.empty());

        // Simulate the database-generated PR ID.
        when(pullRequestRepository.save(any(GitHubPullRequest.class)))
                .thenAnswer(invocation -> {
                    GitHubPullRequest pr = invocation.getArgument(0);
                    ReflectionTestUtils.setField(pr, "id", 100L);
                    return pr;
                });

        when(gitHubClient.fetchReviews(
                "test-owner", "test-repo", 12, "test-token"
        )).thenReturn(List.of(githubReview));

        when(reviewRepository.findByPullRequestIdAndGithubReviewId(
                100L, 501L
        )).thenReturn(Optional.empty());

        when(reviewRepository.save(any(GitHubReview.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        GitHubPullRequestSyncService.SyncResult result =
                syncService.syncTeamRepositories(1L);

        // Assert
        assertEquals(1, result.repositoriesSynced());

        assertEquals(1, result.pullRequestsFetched());
        assertEquals(1, result.pullRequestsSaved());
        assertEquals(0, result.pullRequestsUpdated());
        assertEquals(0, result.pullRequestsSkipped());

        assertEquals(1, result.reviewsFetched());
        assertEquals(1, result.reviewsSaved());
        assertEquals(0, result.reviewsUpdated());
        assertEquals(0, result.reviewsSkipped());

        verify(pullRequestRepository).save(any(GitHubPullRequest.class));
        verify(reviewRepository).save(any(GitHubReview.class));
        verify(repositoryRepository).save(repository);
    }

    @Test
    void shouldUpdateExistingPullRequestAndReview() {

        // Arrange
        GitHubClient.GitHubPullRequest githubPR =
                new GitHubClient.GitHubPullRequest(
                        1001L,
                        12,
                        "Login API completed",
                        "closed",
                        true,
                        "2026-12-01T10:00:00Z",
                        "2026-12-03T10:00:00Z",
                        "2026-12-03T10:00:00Z",
                        "https://github.com/test-owner/test-repo/pull/12",
                        new GitHubClient.GitHubUser(101L, "developer1")
                );

        GitHubClient.GitHubReview githubReview =
                new GitHubClient.GitHubReview(
                        501L,
                        "CHANGES_REQUESTED",
                        "2026-12-02T12:00:00Z",
                        "https://github.com/test-owner/test-repo/pull/12#review",
                        new GitHubClient.GitHubUser(102L, "reviewer1")
                );

        GitHubPullRequest existingPR = new GitHubPullRequest();
        ReflectionTestUtils.setField(existingPR, "id", 100L);

        GitHubReview existingReview = new GitHubReview();
        ReflectionTestUtils.setField(existingReview, "id", 200L);

        when(repositoryRepository.findByTeamIdAndActiveTrue(1L))
                .thenReturn(List.of(repository));

        when(gitHubAppService.generateInstallationToken(12345L))
                .thenReturn("test-token");

        when(gitHubClient.fetchPullRequests(
                "test-owner", "test-repo", "test-token"
        )).thenReturn(List.of(githubPR));

        when(pullRequestRepository.findByRepositoryIdAndGithubPrId(
                1L, 1001L
        )).thenReturn(Optional.of(existingPR));

        when(pullRequestRepository.save(existingPR))
                .thenReturn(existingPR);

        when(gitHubClient.fetchReviews(
                "test-owner", "test-repo", 12, "test-token"
        )).thenReturn(List.of(githubReview));

        when(reviewRepository.findByPullRequestIdAndGithubReviewId(
                100L, 501L
        )).thenReturn(Optional.of(existingReview));

        when(reviewRepository.save(existingReview))
                .thenReturn(existingReview);

        // Act
        GitHubPullRequestSyncService.SyncResult result =
                syncService.syncTeamRepositories(1L);

        // Assert
        assertEquals(0, result.pullRequestsSaved());
        assertEquals(1, result.pullRequestsUpdated());

        assertEquals("closed", existingPR.getState());
        assertTrue(existingPR.isMerged());
        assertEquals("Login API completed", existingPR.getTitle());

        assertEquals(0, result.reviewsSaved());
        assertEquals(1, result.reviewsUpdated());

        assertEquals("CHANGES_REQUESTED", existingReview.getState());

        verify(pullRequestRepository).save(existingPR);
        verify(reviewRepository).save(existingReview);
    }

    @Test
    void shouldSkipInvalidPullRequest() {

        // Arrange
        when(repositoryRepository.findByTeamIdAndActiveTrue(1L))
                .thenReturn(List.of(repository));

        when(gitHubAppService.generateInstallationToken(12345L))
                .thenReturn("test-token");

        when(gitHubClient.fetchPullRequests(
                "test-owner", "test-repo", "test-token"
        )).thenReturn(Arrays.asList((GitHubClient.GitHubPullRequest) null));

        // Act
        GitHubPullRequestSyncService.SyncResult result =
                syncService.syncTeamRepositories(1L);

        // Assert
        assertEquals(1, result.pullRequestsFetched());
        assertEquals(0, result.pullRequestsSaved());
        assertEquals(1, result.pullRequestsSkipped());

        assertEquals(0, result.reviewsFetched());

        verify(pullRequestRepository, never())
                .save(any(GitHubPullRequest.class));

        verify(gitHubClient, never()).fetchReviews(
                any(), any(), any(), any()
        );
    }

    @Test
    void shouldSkipInvalidReview() {

        // Arrange
        GitHubClient.GitHubPullRequest githubPR =
                new GitHubClient.GitHubPullRequest(
                        1001L,
                        12,
                        "Add login API",
                        "open",
                        false,
                        "2026-12-01T10:00:00Z",
                        "2026-12-02T10:00:00Z",
                        null,
                        "https://github.com/test-owner/test-repo/pull/12",
                        new GitHubClient.GitHubUser(101L, "developer1")
                );

        when(repositoryRepository.findByTeamIdAndActiveTrue(1L))
                .thenReturn(List.of(repository));

        when(gitHubAppService.generateInstallationToken(12345L))
                .thenReturn("test-token");

        when(gitHubClient.fetchPullRequests(
                "test-owner", "test-repo", "test-token"
        )).thenReturn(List.of(githubPR));

        when(pullRequestRepository.findByRepositoryIdAndGithubPrId(
                1L, 1001L
        )).thenReturn(Optional.empty());

        when(pullRequestRepository.save(any(GitHubPullRequest.class)))
                .thenAnswer(invocation -> {
                    GitHubPullRequest pr = invocation.getArgument(0);
                    ReflectionTestUtils.setField(pr, "id", 100L);
                    return pr;
                });

        when(gitHubClient.fetchReviews(
                "test-owner", "test-repo", 12, "test-token"
        )).thenReturn(Arrays.asList((GitHubClient.GitHubReview) null));

        // Act
        GitHubPullRequestSyncService.SyncResult result =
                syncService.syncTeamRepositories(1L);

        // Assert
        assertEquals(1, result.pullRequestsSaved());

        assertEquals(1, result.reviewsFetched());
        assertEquals(0, result.reviewsSaved());
        assertEquals(1, result.reviewsSkipped());

        verify(reviewRepository, never())
                .save(any(GitHubReview.class));
    }

    @Test
    void shouldRejectInvalidTeamId() {

        // Act and Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> syncService.syncTeamRepositories(0L)
        );

        verify(repositoryRepository, never())
                .findByTeamIdAndActiveTrue(any());
    }
}
