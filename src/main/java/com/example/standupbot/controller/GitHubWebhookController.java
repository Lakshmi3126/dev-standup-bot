
package com.example.standupbot.controller;

import com.example.standupbot.service.GitHubWebhookService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/github")
public class GitHubWebhookController {

    private final GitHubWebhookService webhookService;

    public GitHubWebhookController(
            GitHubWebhookService webhookService
    ) {
        this.webhookService = webhookService;
    }

    @PostMapping("/webhooks")
    public ResponseEntity<Void> receiveWebhook(
            @RequestHeader("X-GitHub-Event") String event,
            @RequestHeader("X-Hub-Signature-256") String signature,
            @RequestBody byte[] payload
    ) {

        webhookService.processWebhook(
                event,
                signature,
                payload
        );

        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }
}
