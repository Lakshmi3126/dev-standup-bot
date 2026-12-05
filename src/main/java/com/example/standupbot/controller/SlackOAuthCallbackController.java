
package com.example.standupbot.controller;

import com.example.standupbot.entity.SlackOAuthState;
import com.example.standupbot.entity.Team;
import com.example.standupbot.repository.SlackOAuthStateRepository;
import com.example.standupbot.repository.TeamRepository;
import com.example.standupbot.service.SlackOAuthService;
import tools.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/slack/oauth")
public class SlackOAuthCallbackController {

    private final SlackOAuthStateRepository stateRepository;
    private final TeamRepository teamRepository;
    private final SlackOAuthService slackOAuthService;

    public SlackOAuthCallbackController(
            SlackOAuthStateRepository stateRepository,
            TeamRepository teamRepository,
            SlackOAuthService slackOAuthService) {
        this.stateRepository = stateRepository;
        this.teamRepository = teamRepository;
        this.slackOAuthService = slackOAuthService;
    }

    @GetMapping("/callback")
    public ResponseEntity<String> handleCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {

        // Handle authorization denial
        if (error != null) {
            return ResponseEntity.badRequest()
                    .body("Slack authorization was denied.");
        }

        // Validate required parameters
        if (code == null || code.isBlank()
                || state == null || state.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Missing authorization code or state.");
        }

        // Validate OAuth state
        SlackOAuthState oauthState = stateRepository.findById(state)
                .orElse(null);

        if (oauthState == null) {
            return ResponseEntity.badRequest()
                    .body("Invalid OAuth state.");
        }

        if (oauthState.getExpiresAt().isBefore(LocalDateTime.now())) {
            stateRepository.delete(oauthState);

            return ResponseEntity.badRequest()
                    .body("OAuth state has expired. Please try again.");
        }

        // Find the team that initiated OAuth
        Team team = teamRepository.findById(oauthState.getTeamId())
                .orElse(null);

        if (team == null) {
            stateRepository.delete(oauthState);

            return ResponseEntity.badRequest()
                    .body("Team no longer exists.");
        }

        try {
            // Exchange authorization code for Slack token
            JsonNode slackResponse =
                    slackOAuthService.exchangeCodeForToken(code);

            // Check Slack's response
            if (slackResponse == null
                    || !slackResponse.path("ok").asBoolean(false)) {

                stateRepository.delete(oauthState);

                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body("Slack authorization failed.");
            }

            // Extract bot token and workspace information
            String accessToken =
                    slackResponse.path("access_token").asText(null);

            String workspaceId =
                    slackResponse.path("team").path("id").asText(null);

            if (accessToken == null || workspaceId == null) {
                stateRepository.delete(oauthState);

                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body("Slack returned incomplete installation details.");
            }

            // Save Slack configuration against the team
            team.setSlackBotToken(accessToken);
            team.setSlackWorkspaceId(workspaceId);

            teamRepository.save(team);

            // Consume the state after successful connection
            stateRepository.delete(oauthState);

            return ResponseEntity.ok(
                    "Slack workspace connected successfully. Workspace ID: "
                            + workspaceId
            );

        } catch (RestClientException exception) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Could not communicate with Slack. Please try again.");
        }
    }
}