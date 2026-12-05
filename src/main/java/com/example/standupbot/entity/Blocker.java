package com.example.standupbot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "blocker")
public class Blocker {

    public enum Status {
        ACTIVE,
        RESOLVED,
        UNRESOLVED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "standup_id", nullable = false)
    private Long standupId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "first_reported_at", nullable = false)
    private Instant firstReportedAt;

    @Column(name = "last_reported_at", nullable = false)
    private Instant lastReportedAt;

    @Column(name = "consecutive_days", nullable = false)
    private int consecutiveDays;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Long getStandupId() {
        return standupId;
    }

    public void setStandupId(Long standupId) {
        this.standupId = standupId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Instant getFirstReportedAt() {
        return firstReportedAt;
    }

    public void setFirstReportedAt(Instant firstReportedAt) {
        this.firstReportedAt = firstReportedAt;
    }

    public Instant getLastReportedAt() {
        return lastReportedAt;
    }

    public void setLastReportedAt(Instant lastReportedAt) {
        this.lastReportedAt = lastReportedAt;
    }

    public int getConsecutiveDays() {
        return consecutiveDays;
    }

    public void setConsecutiveDays(int consecutiveDays) {
        this.consecutiveDays = consecutiveDays;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
        if (status != null) {
            this.lifecycleStatus = switch (status) {
                case ACTIVE -> LifecycleStatus.OPEN;
                case UNRESOLVED -> LifecycleStatus.BLOCKED;
                case RESOLVED -> LifecycleStatus.RESOLVED;
            };
        }
    }
    public enum LifecycleStatus { OPEN, ASSIGNED, IN_PROGRESS, BLOCKED, RESOLVED, CLOSED }
    @Column(name="assigned_member_id") private Long assignedMemberId;
    @Column(name="assigned_by_member_id") private Long assignedByMemberId;
    @Column(name="assigned_at") private Instant assignedAt;
    @Column(name="resolution_deadline") private Instant resolutionDeadline;
    @Enumerated(EnumType.STRING) @Column(name="lifecycle_status", nullable=false) private LifecycleStatus lifecycleStatus = LifecycleStatus.OPEN;
    @Column(name="resolution_description", columnDefinition="TEXT") private String resolutionDescription;
    @Column(name="resolution_notes", columnDefinition="TEXT") private String resolutionNotes;
    @Column(name="resolved_by_member_id") private Long resolvedByMemberId;
    @Column(name="resolved_at") private Instant resolvedAt;
    public Long getAssignedMemberId(){return assignedMemberId;} public void setAssignedMemberId(Long v){assignedMemberId=v;}
    public Long getAssignedByMemberId(){return assignedByMemberId;} public void setAssignedByMemberId(Long v){assignedByMemberId=v;}
    public Instant getAssignedAt(){return assignedAt;} public void setAssignedAt(Instant v){assignedAt=v;}
    public Instant getResolutionDeadline(){return resolutionDeadline;} public void setResolutionDeadline(Instant v){resolutionDeadline=v;}
    public LifecycleStatus getLifecycleStatus(){return lifecycleStatus;} public void setLifecycleStatus(LifecycleStatus v){lifecycleStatus=v;this.status=v==null?this.status:switch(v){case OPEN,ASSIGNED,IN_PROGRESS->Status.ACTIVE;case BLOCKED->Status.UNRESOLVED;case RESOLVED,CLOSED->Status.RESOLVED;};}
    public String getResolutionDescription(){return resolutionDescription;} public void setResolutionDescription(String v){resolutionDescription=v;}
    public String getResolutionNotes(){return resolutionNotes;} public void setResolutionNotes(String v){resolutionNotes=v;}
    public Long getResolvedByMemberId(){return resolvedByMemberId;} public void setResolvedByMemberId(Long v){resolvedByMemberId=v;}
    public Instant getResolvedAt(){return resolvedAt;} public void setResolvedAt(Instant v){resolvedAt=v;}

}
