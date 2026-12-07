package com.example.standupbot.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "slack.oauth")
public class SlackOAuthProperties {

    private String clientId;
    private String clientSecret;
    private String redirectUri;
}
