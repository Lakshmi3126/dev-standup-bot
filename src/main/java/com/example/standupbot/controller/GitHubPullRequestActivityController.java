package com.example.standupbot.controller;

import com.example.standupbot.dto.GitHubPullRequestResponse;
import com.example.standupbot.service.GitHubPullRequestActivityService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;

@RestController
@RequestMapping("/api/teams/{teamId}/github/pull-requests")
public class GitHubPullRequestActivityController {

    private final GitHubPullRequestActivityService activityService;

    public GitHubPullRequestActivityController(
            GitHubPullRequestActivityService activityService
    ) {
        this.activityService = activityService;
    }

    @GetMapping
    public Page<GitHubPullRequestResponse> getPullRequests(
            @PathVariable Long teamId,

            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Long repositoryId,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            OffsetDateTime from,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            OffsetDateTime to,

            @PageableDefault(
                    size = 20,
                    sort = "githubCreatedAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return activityService.getPullRequests(
                teamId,
                memberId,
                repositoryId,
                from,
                to,
                pageable
        );
    }
}