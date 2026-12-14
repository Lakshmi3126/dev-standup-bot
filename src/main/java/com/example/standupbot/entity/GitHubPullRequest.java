
package com.example.standupbot.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
    name = "github_pull_request",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_github_pr_repository_id",
            columnNames = {"repository_id", "github_pr_id"}
        ),
        @UniqueConstraint(
            name = "uq_github_pr_repository_number",
            columnNames = {"repository_id", "pr_number"}
        )
    },
    indexes = {
        @Index(
            name = "idx_github_pr_repository",
            columnList = "repository_id"
        ),
        @Index(
            name = "idx_github_pr_author_date",
            columnList = "author_github_id, github_created_at"
        ),
        @Index(
            name = "idx_github_pr_state",
            columnList = "repository_id, state"
        )
    }
)
public class GitHubPullRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repository_id", nullable = false)
    private GitHubRepository repository;

    @Column(name = "github_pr_id", nullable = false)
    private Long githubPrId;

    @Column(name = "pr_number", nullable = false)
    private Integer prNumber;

    @Column(nullable = false, length = 512)
    private String title;

    @Column(name = "author_github_id")
    private Long authorGithubId;

    @Column(name = "author_username")
    private String authorUsername;

    @Column(nullable = false, length = 20)
    private String state;

    @Column(nullable = false)
    private boolean merged;

    @Column(name = "github_created_at", nullable = false)
    private OffsetDateTime githubCreatedAt;

    @Column(name = "github_updated_at", nullable = false)
    private OffsetDateTime githubUpdatedAt;

    @Column(name = "merged_at")
    private OffsetDateTime mergedAt;

    @Column(name = "pr_url", nullable = false, length = 512)
    private String prUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GitHubPullRequest() {
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public Long getId() {
        return id;
    }

    public GitHubRepository getRepository() {
        return repository;
    }

    public void setRepository(GitHubRepository repository) {
        this.repository = repository;
    }

    public Long getGithubPrId() {
        return githubPrId;
    }

    public void setGithubPrId(Long githubPrId) {
        this.githubPrId = githubPrId;
    }

    public Integer getPrNumber() {
        return prNumber;
    }

    public void setPrNumber(Integer prNumber) {
        this.prNumber = prNumber;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Long getAuthorGithubId() {
        return authorGithubId;
    }

    public void setAuthorGithubId(Long authorGithubId) {
        this.authorGithubId = authorGithubId;
    }

    public String getAuthorUsername() {
        return authorUsername;
    }

    public void setAuthorUsername(String authorUsername) {
        this.authorUsername = authorUsername;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public boolean isMerged() {
        return merged;
    }

    public void setMerged(boolean merged) {
        this.merged = merged;
    }

    public OffsetDateTime getGithubCreatedAt() {
        return githubCreatedAt;
    }

    public void setGithubCreatedAt(OffsetDateTime githubCreatedAt) {
        this.githubCreatedAt = githubCreatedAt;
    }

    public OffsetDateTime getGithubUpdatedAt() {
        return githubUpdatedAt;
    }

    public void setGithubUpdatedAt(OffsetDateTime githubUpdatedAt) {
        this.githubUpdatedAt = githubUpdatedAt;
    }

    public OffsetDateTime getMergedAt() {
        return mergedAt;
    }

    public void setMergedAt(OffsetDateTime mergedAt) {
        this.mergedAt = mergedAt;
    }

    public String getPrUrl() {
        return prUrl;
    }

    public void setPrUrl(String prUrl) {
        this.prUrl = prUrl;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
