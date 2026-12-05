package com.example.standupbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public class CreateTeamRequest {

    @NotBlank(message = "Team name is required")
    private String name;

    @NotBlank(message = "Timezone is required")
    private String timezone;

    @NotNull(message = "Deadline is required")
    private LocalTime deadline;

    // Slack credentials are now supplied through the Slack OAuth connection flow.
    // Kept optional for backward compatibility with older clients.
    private String webhookUrl;
    private String slackBotToken;
    private String slackWorkspaceId;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }

    public LocalTime getDeadline() { return deadline; }
    public void setDeadline(LocalTime deadline) { this.deadline = deadline; }

    public String getWebhookUrl() { return webhookUrl; }
    public void setWebhookUrl(String webhookUrl) { this.webhookUrl = webhookUrl; }

    public String getSlackBotToken() { return slackBotToken; }
    public void setSlackBotToken(String slackBotToken) { this.slackBotToken = slackBotToken; }

    public String getSlackWorkspaceId() { return slackWorkspaceId; }
    public void setSlackWorkspaceId(String slackWorkspaceId) { this.slackWorkspaceId = slackWorkspaceId; }
}
