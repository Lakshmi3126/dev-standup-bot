
package com.example.standupbot.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
    name = "github_review",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_github_review_pr_review_id",
            columnNames = {"pull_request_id", "github_review_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_github_review_pull_request",
            columnList = "pull_request_id"
        ),
        @Index(
            name = "idx_github_review_reviewer_date",
            columnList = "reviewer_github_id, submitted_at"
        )
    }
)
public class GitHubReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pull_request_id", nullable = false)
    private GitHubPullRequest pullRequest;

    @Column(name = "github_review_id", nullable = false)
    private Long githubReviewId;

    @Column(name = "reviewer_github_id")
    private Long reviewerGithubId;

    @Column(name = "reviewer_username")
    private String reviewerUsername;

    @Column(nullable = false, length = 30)
    private String state;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "review_url", length = 512)
    private String reviewUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GitHubReview() {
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

    public GitHubPullRequest getPullRequest() {
        return pullRequest;
    }

    public void setPullRequest(GitHubPullRequest pullRequest) {
        this.pullRequest = pullRequest;
    }

    public Long getGithubReviewId() {
        return githubReviewId;
    }

    public void setGithubReviewId(Long githubReviewId) {
        this.githubReviewId = githubReviewId;
    }

    public Long getReviewerGithubId() {
        return reviewerGithubId;
    }

    public void setReviewerGithubId(Long reviewerGithubId) {
        this.reviewerGithubId = reviewerGithubId;
    }

    public String getReviewerUsername() {
        return reviewerUsername;
    }

    public void setReviewerUsername(String reviewerUsername) {
        this.reviewerUsername = reviewerUsername;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public OffsetDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(OffsetDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public String getReviewUrl() {
        return reviewUrl;
    }

    public void setReviewUrl(String reviewUrl) {
        this.reviewUrl = reviewUrl;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
