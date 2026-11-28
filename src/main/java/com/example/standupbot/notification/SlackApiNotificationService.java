
package com.example.standupbot.notification;

import com.example.standupbot.exception.SlackDeliveryException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.Map;

@Service
public class SlackApiNotificationService {

    private final RestClient restClient;

    public SlackApiNotificationService(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    public void send(String botToken, String channelId, String message) {

        if (botToken == null || botToken.isBlank()) {
            throw new SlackDeliveryException("Slack bot token is missing");
        }

        if (channelId == null || channelId.isBlank()) {
            throw new SlackDeliveryException("Slack channel ID is missing");
        }

        if (message == null || message.isBlank()) {
            throw new SlackDeliveryException("Slack message is empty");
        }

        try {
            JsonNode response = restClient.post()
                    .uri("https://slack.com/api/chat.postMessage")
                    .header("Authorization", "Bearer " + botToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "channel", channelId,
                            "text", message
                    ))
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || !response.path("ok").asBoolean(false)) {
                String error = response == null
                        ? "Empty response from Slack"
                        : response.path("error").asString("Unknown Slack error");

                throw new SlackDeliveryException(
                        "Slack API message delivery failed: " + error);
            }

        } catch (SlackDeliveryException e) {
            throw e;
        } catch (Exception e) {
            throw new SlackDeliveryException(
                    "Failed to deliver Slack API notification", e);
        }
    }
}
