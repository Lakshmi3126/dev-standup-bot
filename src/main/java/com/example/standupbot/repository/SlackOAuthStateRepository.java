package com.example.standupbot.repository;

import com.example.standupbot.entity.SlackOAuthState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SlackOAuthStateRepository
        extends JpaRepository<SlackOAuthState, String> {

    Optional<SlackOAuthState> findByState(String state);
}