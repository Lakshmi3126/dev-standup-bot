
package com.example.standupbot.controller;

import com.example.standupbot.dto.GitHubClaimVerificationResponse;
import com.example.standupbot.service.GitHubClaimVerificationService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teams/{teamId}/standups")
public class GitHubClaimVerificationController {

    private final GitHubClaimVerificationService verificationService;

    public GitHubClaimVerificationController(
            GitHubClaimVerificationService verificationService
    ) {
        this.verificationService = verificationService;
    }

    @GetMapping("/{standupId}/verification")
    public ResponseEntity<GitHubClaimVerificationResponse> verifyClaim(
            @PathVariable Long teamId,
            @PathVariable Long standupId
    ) {
        return ResponseEntity.ok(
                verificationService.verifyClaim(teamId, standupId)
        );
    }
}
