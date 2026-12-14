
package com.example.standupbot.config;

import com.example.standupbot.filter.JwtFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtFilter jwtFilter;

    public SecurityConfig(JwtFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .authorizeHttpRequests(auth -> auth

                        // Anyone can register or log in
                        .requestMatchers(
                                "/api/auth/register",
                                "/api/auth/login"
                        ).permitAll()

                        // TASK APIs

                        // Only ADMIN can create tasks
                        .requestMatchers(HttpMethod.POST,
                                "/api/teams/*/tasks")
                        .hasRole("ADMIN")

                        // Only ADMIN can update or reassign tasks
                        .requestMatchers(HttpMethod.PUT,
                                "/api/teams/*/tasks/*")
                        .hasRole("ADMIN")

                        // Only ADMIN can delete tasks
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/teams/*/tasks/*")
                        .hasRole("ADMIN")

                        // ADMIN and EMPLOYEE can read team tasks
                        .requestMatchers(HttpMethod.GET,
                                "/api/teams/*/tasks")
                        .hasAnyRole("ADMIN", "EMPLOYEE")

                        // ADMIN and EMPLOYEE can read individual tasks
                        .requestMatchers(HttpMethod.GET,
                                "/api/teams/*/tasks/*")
                        .hasAnyRole("ADMIN", "EMPLOYEE")

                        // ADMIN and EMPLOYEE can read member tasks
                        .requestMatchers(HttpMethod.GET,
                                "/api/teams/*/members/*/tasks")
                        .hasAnyRole("ADMIN", "EMPLOYEE")
// MEMBER APIs

// Only ADMIN can create members
                                .requestMatchers(HttpMethod.POST,
                                        "/api/teams/*/members")
                                .hasRole("ADMIN")

// Only ADMIN can update members
                                .requestMatchers(HttpMethod.PUT,
                                        "/api/teams/*/members/*")
                                .hasRole("ADMIN")

// Only ADMIN can delete members
                                .requestMatchers(HttpMethod.DELETE,
                                        "/api/teams/*/members/*")
                                .hasRole("ADMIN")

// ADMIN and EMPLOYEE can view members
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/members")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/members/*")
                                .hasAnyRole("ADMIN", "EMPLOYEE")
                                // TEAM APIs

// Only ADMIN can create teams
                                .requestMatchers(HttpMethod.POST, "/api/teams")
                                .hasRole("ADMIN")

// Only ADMIN can update teams
                                .requestMatchers(HttpMethod.PUT, "/api/teams/*")
                                .hasRole("ADMIN")

// Only ADMIN can delete teams
                                .requestMatchers(HttpMethod.DELETE, "/api/teams/*")
                                .hasRole("ADMIN")

// ADMIN and EMPLOYEE can view all teams endpoint
                                .requestMatchers(HttpMethod.GET, "/api/teams")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// ADMIN and EMPLOYEE can view a team by ID
                                .requestMatchers(HttpMethod.GET, "/api/teams/*")
                                .hasAnyRole("ADMIN", "EMPLOYEE")
                        // All remaining endpoints require login
                                // STANDUP APIs

// ADMIN and EMPLOYEE can submit standups
                                .requestMatchers(HttpMethod.POST,
                                        "/api/teams/*/standups")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// ADMIN and EMPLOYEE can access member standups
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/members/*/standups")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// Only ADMIN can view standups by date range
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/standups")
                                .hasRole("ADMIN")

// Only ADMIN can view today's team standups
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/standups/today")
                                .hasRole("ADMIN")
                                // BLOCKER APIs

// Only ADMIN can view all team blockers
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/blockers")
                                .hasRole("ADMIN")

// ADMIN and EMPLOYEE can view member blockers
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/members/*/blockers")
                                .hasAnyRole("ADMIN", "EMPLOYEE")
                                // BLOCKER LIFECYCLE APIs

// Only ADMIN can assign blockers
                                .requestMatchers(HttpMethod.POST,
                                        "/api/teams/*/blockers/*/assign")
                                .hasRole("ADMIN")

// ADMIN and EMPLOYEE can update blocker status
                                .requestMatchers(HttpMethod.PUT,
                                        "/api/blockers/*/status")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// ADMIN and EMPLOYEE can add comments
                                .requestMatchers(HttpMethod.POST,
                                        "/api/blockers/*/comments")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// ADMIN and EMPLOYEE can view comments
                                .requestMatchers(HttpMethod.GET,
                                        "/api/blockers/*/comments")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// Only ADMIN can change deadlines
                                .requestMatchers(HttpMethod.PUT,
                                        "/api/blockers/*/deadline")
                                .hasRole("ADMIN")

// ADMIN and EMPLOYEE can view blocker history
                                .requestMatchers(HttpMethod.GET,
                                        "/api/blockers/*/history")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// ADMIN and EMPLOYEE can resolve blockers
                                .requestMatchers(HttpMethod.POST,
                                        "/api/blockers/*/resolve")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// ADMIN and EMPLOYEE can view assigned blockers
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/blockers/assigned/*")
                                .hasAnyRole("ADMIN", "EMPLOYEE")

// Only ADMIN can view overdue blockers
                                .requestMatchers(HttpMethod.GET,
                                        "/api/teams/*/blockers/overdue")
                                .hasRole("ADMIN")
                        .anyRequest().authenticated()
                )

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                .addFilterBefore(
                        jwtFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
