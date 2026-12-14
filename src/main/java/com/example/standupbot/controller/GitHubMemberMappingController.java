package com.example.standupbot.controller;

import com.example.standupbot.dto.GitHubMemberMappingRequest;
import com.example.standupbot.service.GitHubMemberMappingService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teams/{teamId}/members")
public class GitHubMemberMappingController {

    private final GitHubMemberMappingService mappingService;

    public GitHubMemberMappingController(
            GitHubMemberMappingService mappingService
    ) {
        this.mappingService = mappingService;
    }

    @PutMapping("/{memberId}/github")
    public ResponseEntity<Void> mapGithubAccount(
            @PathVariable Long teamId,
            @PathVariable Long memberId,
            @Valid @RequestBody GitHubMemberMappingRequest request
    ) {
        mappingService.mapGithubAccount(teamId, memberId, request);

        return ResponseEntity.noContent().build();
    }
}