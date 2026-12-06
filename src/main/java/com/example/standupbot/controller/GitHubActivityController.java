package com.example.standupbot.controller;

import com.example.standupbot.dto.GitHubActivityResponse;
import com.example.standupbot.service.GitHubActivityService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;

@RestController
@RequestMapping("/api/teams/{teamId}/github/activity")
public class GitHubActivityController {

    private final GitHubActivityService activityService;

    public GitHubActivityController(
            GitHubActivityService activityService
    ) {
        this.activityService = activityService;
    }

    @GetMapping
    public Page<GitHubActivityResponse> getActivity(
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
                    sort = "committedAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return activityService.getActivity(
                teamId,
                memberId,
                repositoryId,
                from,
                to,
                pageable
        );
    }
}