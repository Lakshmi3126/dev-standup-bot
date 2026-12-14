package com.example.standupbot.dto;

import com.example.standupbot.entity.Blocker;

import java.time.Instant;

public record BlockerResponse(
        Long id,
        Long memberId,
        Long standupId,
        String description,
        Instant firstReportedAt,
        Instant lastReportedAt,
        int consecutiveDays,
        Blocker.Status status,
        Blocker.LifecycleStatus lifecycleStatus,
        Long assignedMemberId,
        Long assignedByMemberId,
        Instant assignedAt,
        Instant deadline,
        String resolutionDescription,
        String resolutionNotes,
        Long resolvedByMemberId,
        Instant resolvedAt
) {
    /** Keeps existing Java callers source-compatible while lifecycle fields are added to JSON. */
    public BlockerResponse(Long id, Long memberId, Long standupId, String description,
            Instant firstReportedAt, Instant lastReportedAt, int consecutiveDays,
            Blocker.Status status) {
        this(id, memberId, standupId, description, firstReportedAt, lastReportedAt,
                consecutiveDays, status, null, null, null, null, null,
                null, null, null, null);
    }

    public static BlockerResponse from(Blocker blocker) {
        return new BlockerResponse(
                blocker.getId(), blocker.getMemberId(), blocker.getStandupId(),
                blocker.getDescription(), blocker.getFirstReportedAt(),
                blocker.getLastReportedAt(), blocker.getConsecutiveDays(),
                blocker.getStatus(), blocker.getLifecycleStatus(),
                blocker.getAssignedMemberId(), blocker.getAssignedByMemberId(),
                blocker.getAssignedAt(), blocker.getResolutionDeadline(),
                blocker.getResolutionDescription(), blocker.getResolutionNotes(),
                blocker.getResolvedByMemberId(), blocker.getResolvedAt());
    }
}
