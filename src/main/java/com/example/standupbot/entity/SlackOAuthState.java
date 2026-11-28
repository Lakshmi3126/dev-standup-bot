package com.example.standupbot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "slack_oauth_state")
@Getter
@Setter
public class SlackOAuthState {

    @Id
    @Column(name = "state", nullable = false)
    private String state;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
