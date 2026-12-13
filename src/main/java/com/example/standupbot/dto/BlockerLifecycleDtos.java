package com.example.standupbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;

public final class BlockerLifecycleDtos {
    private BlockerLifecycleDtos() {}

    public enum Status { OPEN, ASSIGNED, IN_PROGRESS, BLOCKED, RESOLVED, CLOSED }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AssignRequest(
            @NotNull Long assigneeMemberId,
            Instant deadline) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StatusRequest(
            @NotNull Status status) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CommentRequest(
            @NotBlank @Size(max = 10000) String text) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DeadlineRequest(
            @NotNull Instant deadline) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ResolveRequest(
            @NotBlank @Size(max = 10000) String description,
            @Size(max = 10000) String notes) {}

    public record LifecycleResponse(
            Long blockerId,
            Long assignedMemberId,
            Long assignedByMemberId,
            Instant assignedAt,
            Instant deadline,
            Status status,
            String resolutionDescription,
            String resolutionNotes,
            Long resolvedByMemberId,
            Instant resolvedAt) {}

    public record CommentResponse(Long id, Long blockerId, Long authorMemberId, String text, Instant createdAt) {}
    public record HistoryResponse(Long id, String eventType, Long actorMemberId, String previousValue, String newValue, Instant occurredAt) {}
}
