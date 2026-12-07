package com.example.standupbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class BlockerLifecycleDtos {
    private BlockerLifecycleDtos() {}

    public enum Status { OPEN, ASSIGNED, IN_PROGRESS, BLOCKED, RESOLVED, CLOSED }

    public record AssignRequest(
            @NotNull Long assigneeMemberId,
            @NotNull Long actorMemberId,
            Instant deadline) {}

    public record StatusRequest(
            @NotNull Status status,
            @NotNull Long actorMemberId) {}

    public record CommentRequest(
            @NotNull Long actorMemberId,
            @NotBlank @Size(max = 10000) String text) {}

    public record DeadlineRequest(
            @NotNull Long actorMemberId,
            @NotNull Instant deadline) {}

    public record ResolveRequest(
            @NotNull Long actorMemberId,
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
