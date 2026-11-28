package com.example.standupbot.controller;

import com.example.standupbot.entity.Team;
import com.example.standupbot.repository.TeamRepository;
import com.example.standupbot.service.SlackOAuthService;
import tools.jackson.databind.JsonNode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teams")
public class SlackChannelController {

    private final TeamRepository teamRepository;
    private final SlackOAuthService slackOAuthService;

    public SlackChannelController(
            TeamRepository teamRepository,
            SlackOAuthService slackOAuthService) {
        this.teamRepository = teamRepository;
        this.slackOAuthService = slackOAuthService;
    }

    @GetMapping("/{teamId}/slack/channels")
    public ResponseEntity<?> getChannels(@PathVariable Long teamId) {

        Team team = teamRepository.findById(teamId)
                .orElse(null);

        if (team == null) {
            return ResponseEntity.notFound().build();
        }

        if (team.getSlackBotToken() == null
                || team.getSlackBotToken().isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Slack workspace is not connected.");
        }

        JsonNode response =
                slackOAuthService.getChannels(team.getSlackBotToken());

        if (response == null
                || !response.path("ok").asBoolean(false)) {
            return ResponseEntity.badRequest()
                    .body("Could not retrieve Slack channels.");
        }

        return ResponseEntity.ok(response.path("channels"));
    }

    @PutMapping("/{teamId}/slack/channel")
public ResponseEntity<String> saveChannel(
        @PathVariable Long teamId,
        @RequestParam String channelId) {

    Team team = teamRepository.findById(teamId)
            .orElse(null);

    if (team == null) {
        return ResponseEntity.notFound().build();
    }

    if (team.getSlackBotToken() == null
            || team.getSlackBotToken().isBlank()) {
        return ResponseEntity.badRequest()
                .body("Slack workspace is not connected.");
    }

    team.setSlackChannelId(channelId);
    teamRepository.save(team);

    return ResponseEntity.ok("Slack channel saved successfully.");
}
}
