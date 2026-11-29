package com.example.standupbot.controller;

import com.example.standupbot.entity.Team;
import com.example.standupbot.notification.NotificationService;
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
    private final NotificationService notificationService;

    public SlackChannelController(
            TeamRepository teamRepository,
            SlackOAuthService slackOAuthService,
            NotificationService notificationService) {
        this.teamRepository = teamRepository;
        this.slackOAuthService = slackOAuthService;
        this.notificationService = notificationService;
    }

    @GetMapping("/{teamId}/slack/channels")
    public ResponseEntity<?> getChannels(@PathVariable Long teamId) {

        Team team = teamRepository.findById(teamId).orElse(null);

        if (team == null) {
            return ResponseEntity.notFound().build();
        }

        String token = team.getSlackBotToken();

        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Slack workspace is not connected.");
        }

        JsonNode response = slackOAuthService.getChannels(token);

        if (response == null || !response.path("ok").asBoolean(false)) {
            return ResponseEntity.badRequest()
                    .body("Could not retrieve Slack channels.");
        }

        return ResponseEntity.ok(response.path("channels"));
    }

    @PutMapping("/{teamId}/slack/channel")
    public ResponseEntity<String> saveChannel(
            @PathVariable Long teamId,
            @RequestParam String channelId) {

        Team team = teamRepository.findById(teamId).orElse(null);

        if (team == null) {
            return ResponseEntity.notFound().build();
        }

        String token = team.getSlackBotToken();

        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Slack workspace is not connected.");
        }

        if (channelId == null || channelId.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("A Slack channel ID is required.");
        }

        JsonNode joinResponse =
                slackOAuthService.joinChannel(token, channelId);

        if (joinResponse == null
                || !joinResponse.path("ok").asBoolean(false)) {

            String slackError = joinResponse == null
                    ? "unknown_error"
                    : joinResponse.path("error").asText("unknown_error");

            if ("method_not_supported_for_channel".equals(slackError)
                    || "channel_not_found".equals(slackError)) {
                return ResponseEntity.badRequest()
                        .body("Slack could not join this channel. "
                                + "For a private channel, invite the bot "
                                + "to the channel in Slack first.");
            }

            return ResponseEntity.badRequest()
                    .body("Slack could not add the bot to this channel: "
                            + slackError);
        }

        team.setSlackChannelId(channelId);
        teamRepository.save(team);

        return ResponseEntity.ok(
                "Bot joined and Slack channel saved successfully.");
    }

    @PostMapping("/{teamId}/slack/test-message")
    public ResponseEntity<String> sendTestMessage(
            @PathVariable Long teamId) {

        Team team = teamRepository.findById(teamId).orElse(null);

        if (team == null) {
            return ResponseEntity.notFound().build();
        }

        String token = team.getSlackBotToken();
        String channelId = team.getSlackChannelId();

        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Slack workspace is not connected.");
        }

        if (channelId == null || channelId.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Save a Slack channel for this team first.");
        }

        String message = "✅ Test message from Dev StandUp Bot"
                + "\nTeam: " + team.getName()
                + "\nTeam ID: " + team.getId()
                + "\nThis message confirms this team's saved Slack channel.";

        try {
            notificationService.sendChannelMessage(
                    token, channelId, message);

            return ResponseEntity.ok(
                    "Test message sent to the team's saved Slack channel.");

        } catch (RuntimeException ex) {
            return ResponseEntity.badRequest()
                    .body("Could not send the Slack test message: "
                            + ex.getMessage());
        }
    }
}