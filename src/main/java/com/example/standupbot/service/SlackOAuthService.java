
package com.example.standupbot.service;

import com.example.standupbot.config.SlackOAuthProperties;
import tools.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class SlackOAuthService {

    private final SlackOAuthProperties properties;
    private final RestClient restClient;

    public SlackOAuthService(SlackOAuthProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.create();
    }

    public String buildAuthorizationUrl(String state) {
        return UriComponentsBuilder
                .fromUriString("https://slack.com/oauth/v2/authorize")
                .queryParam("client_id", properties.getClientId())
                .queryParam("scope", "chat:write,users:read,channels:read,groups:read,channels:join")
                .queryParam("redirect_uri", properties.getRedirectUri())
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }

    public JsonNode exchangeCodeForToken(String code) {

        MultiValueMap<String, String> formData =
                new LinkedMultiValueMap<>();

        formData.add("client_id", properties.getClientId());
        formData.add("client_secret", properties.getClientSecret());
        formData.add("code", code);
        formData.add("redirect_uri", properties.getRedirectUri());

        return restClient.post()
                .uri("https://slack.com/api/oauth.v2.access")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(formData)
                .retrieve()
                .body(JsonNode.class);
    }
    public JsonNode getChannels(String accessToken) {

    return restClient.get()
            .uri("https://slack.com/api/conversations.list?types=public_channel,private_channel&exclude_archived=true&limit=200")
            .header("Authorization", "Bearer " + accessToken)
            .retrieve()
            .body(JsonNode.class);
}
public JsonNode joinChannel(String accessToken, String channelId) {
    MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
    formData.add("channel", channelId);

    return restClient.post()
            .uri("https://slack.com/api/conversations.join")
            .header("Authorization", "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(formData)
            .retrieve()
            .body(JsonNode.class);
}
}
