
package com.example.standupbot.controller;

import com.example.standupbot.entity.SlackOAuthState;
import com.example.standupbot.repository.SlackOAuthStateRepository;
import com.example.standupbot.repository.TeamRepository;
import com.example.standupbot.service.SlackOAuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@RestController
@RequestMapping("/api/teams")
public class SlackOAuthController {

    private final SlackOAuthService slackOAuthService;
    private final SlackOAuthStateRepository stateRepository;
    private final TeamRepository teamRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    public SlackOAuthController(
            SlackOAuthService slackOAuthService,
            SlackOAuthStateRepository stateRepository,
            TeamRepository teamRepository) {
        this.slackOAuthService = slackOAuthService;
        this.stateRepository = stateRepository;
        this.teamRepository = teamRepository;
    }

    @GetMapping("/{teamId}/slack/connect")
    public ResponseEntity<Void> connectSlack(@PathVariable Long teamId) {

        // Check whether the team exists
        if (!teamRepository.existsById(teamId)) {
            return ResponseEntity.notFound().build();
        }

        // Generate a secure random state
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        String state = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        // Store the state with a 10-minute expiry
        SlackOAuthState oauthState = new SlackOAuthState();
        oauthState.setState(state);
        oauthState.setTeamId(teamId);
        oauthState.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        oauthState.setCreatedAt(LocalDateTime.now());

        stateRepository.save(oauthState);

        // Redirect the user to Slack
        String authorizationUrl =
                slackOAuthService.buildAuthorizationUrl(state);

        return ResponseEntity.status(302)
                .location(URI.create(authorizationUrl))
                .build();
    }
}
