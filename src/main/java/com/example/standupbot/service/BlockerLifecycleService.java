package com.example.standupbot.service;

import com.example.standupbot.dto.BlockerLifecycleDtos.*;
import com.example.standupbot.dto.BlockerResponse;
import com.example.standupbot.entity.*;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.exception.TeamMemberMismatchException;
import com.example.standupbot.exception.ValidationException;
import com.example.standupbot.notification.NotificationService;
import com.example.standupbot.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
public class BlockerLifecycleService {
    private static final Logger log = LoggerFactory.getLogger(BlockerLifecycleService.class);
    private final BlockerRepository blockers;
    private final StandupRepository standups;
    private final MemberRepository members;
    private final TeamRepository teams;
    private final BlockerHistoryRepository histories;
    private final BlockerCommentRepository comments;
    private final BlockerAiAnalysisRepository analyses;
    private final NotificationService notifications;
    private final Clock clock;
    private final AuthenticatedActorService actors;

    public BlockerLifecycleService(BlockerRepository blockers, StandupRepository standups,
            MemberRepository members, TeamRepository teams, BlockerHistoryRepository histories,
            BlockerCommentRepository comments, BlockerAiAnalysisRepository analyses,
            NotificationService notifications, Clock clock, AuthenticatedActorService actors) {
        this.blockers = blockers;
        this.standups = standups;
        this.members = members; this.teams = teams;
        this.histories = histories;
        this.comments = comments;
        this.analyses = analyses;
        this.notifications = notifications;
        this.clock = clock;
        this.actors = actors;
    }

    @Transactional
    public LifecycleResponse assign(Long teamId, Long blockerId, AssignRequest request) {
        Member actor = actors.requireAdminMemberForTeam(teamId);
        Blocker blocker = blocker(blockerId, teamId);
        Member assignee = members.findByIdAndTeamId(request.assigneeMemberId(), teamId)
                .orElseThrow(() -> new TeamMemberMismatchException("Assignee must belong to the blocker team"));
        validateFuture(request.deadline());

        Long previousAssignee = blocker.getAssignedMemberId();
        Instant previousDeadline = blocker.getResolutionDeadline();
        if (request.deadline() != null
                && !Objects.equals(request.deadline(), previousDeadline)
                && Objects.equals(actor.getId(), previousAssignee)) {
            throw new ValidationException("The assigned developer cannot change the resolution deadline");
        }
        Instant now = clock.instant();
        blocker.setAssignedMemberId(assignee.getId());
        blocker.setAssignedByMemberId(actor.getId());
        blocker.setAssignedAt(now);
        if (request.deadline() != null) blocker.setResolutionDeadline(request.deadline());
        if (blocker.getLifecycleStatus() == Blocker.LifecycleStatus.OPEN) {
            blocker.setLifecycleStatus(Blocker.LifecycleStatus.ASSIGNED);
        }
        blockers.saveAndFlush(blocker);
        history(blocker, previousAssignee == null ? "ASSIGNED" : "REASSIGNED", actor.getId(),
                value(previousAssignee), value(assignee.getId()));
        if (request.deadline() != null && !request.deadline().equals(previousDeadline)) {
            history(blocker, previousDeadline == null ? "DEADLINE_SET" : "DEADLINE_CHANGED",
                    actor.getId(), value(previousDeadline), value(request.deadline()));
        }
        scheduleAssignmentDm(blocker.getId(), teamId, assignee.getId(), actor.getName());
        return response(blocker);
    }

    @Transactional
    public LifecycleResponse status(Long blockerId, StatusRequest request) {
        Blocker blocker = blocker(blockerId, null);
        Member actor = actors.requireMemberForTeam(teamId(blocker));
        requireAssigned(actor, blocker);
        Blocker.LifecycleStatus next = Blocker.LifecycleStatus.valueOf(request.status().name());
        Blocker.LifecycleStatus previous = blocker.getLifecycleStatus();
        if (next == previous) return response(blocker);
        if (next == Blocker.LifecycleStatus.RESOLVED) {
            throw new ValidationException("Use the resolve endpoint to provide resolution details");
        }
        if (!validTransition(previous, next)) {
            throw new ValidationException("Invalid blocker status transition: " + previous + " to " + next);
        }
        blocker.setLifecycleStatus(next);
        blockers.save(blocker);
        history(blocker, "STATUS_CHANGED", actor.getId(), previous.name(), next.name());
        return response(blocker);
    }

    @Transactional
    public LifecycleResponse deadline(Long blockerId, DeadlineRequest request) {
        Blocker blocker = blocker(blockerId, null);
        Long blockerTeamId = teamId(blocker);
        Member actor = actors.requireAdminMemberForTeam(blockerTeamId);
        if (Objects.equals(actor.getId(), blocker.getAssignedMemberId())) {
            throw new ValidationException("The assigned developer cannot change the resolution deadline");
        }
        if (closed(blocker)) throw new ValidationException("Resolved or closed blockers cannot have a deadline changed");
        validateFuture(request.deadline());
        Instant previous = blocker.getResolutionDeadline();
        blocker.setResolutionDeadline(request.deadline());
        blockers.save(blocker);
        if (!Objects.equals(previous, request.deadline())) {
            history(blocker, previous == null ? "DEADLINE_SET" : "DEADLINE_CHANGED",
                    actor.getId(), value(previous), value(request.deadline()));
        }
        return response(blocker);
    }

    @Transactional
    public LifecycleResponse resolve(Long blockerId, ResolveRequest request) {
        Blocker blocker = blocker(blockerId, null);
        Member actor = actors.requireMemberForTeam(teamId(blocker));
        requireAssigned(actor, blocker);
        Blocker.LifecycleStatus previous = blocker.getLifecycleStatus();
        if (previous != Blocker.LifecycleStatus.ASSIGNED
                && previous != Blocker.LifecycleStatus.IN_PROGRESS
                && previous != Blocker.LifecycleStatus.BLOCKED) {
            throw new ValidationException("Only assigned, in-progress, or blocked issues can be resolved");
        }
        blocker.setLifecycleStatus(Blocker.LifecycleStatus.RESOLVED);
        blocker.setResolutionDescription(request.description().trim());
        blocker.setResolutionNotes(request.notes());
        blocker.setResolvedByMemberId(actor.getId());
        blocker.setResolvedAt(clock.instant());
        blockers.save(blocker);
        history(blocker, "RESOLVED", actor.getId(), previous.name(), request.description().trim());
        return response(blocker);
    }

    @Transactional
    public CommentResponse addComment(Long blockerId, CommentRequest request) {
        Blocker blocker = blocker(blockerId, null);
        Member actor = actors.requireMemberForTeam(teamId(blocker));
        requireAssigned(actor, blocker);
        BlockerComment comment = new BlockerComment();
        comment.setBlockerId(blockerId);
        comment.setAuthorMemberId(actor.getId());
        comment.setText(request.text().trim());
        comment.setCreatedAt(clock.instant());
        comment = comments.save(comment);
        history(blocker, "COMMENT_ADDED", actor.getId(), null, comment.getId().toString());
        return new CommentResponse(comment.getId(), blockerId, comment.getAuthorMemberId(), comment.getText(), comment.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long blockerId) {
        Blocker blocker = blocker(blockerId, null);
        requireReadAccess(blocker);
        return comments.findByBlockerIdOrderByCreatedAtAsc(blockerId).stream()
                .map(c -> new CommentResponse(c.getId(), blockerId, c.getAuthorMemberId(), c.getText(), c.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<HistoryResponse> history(Long blockerId) {
        Blocker blocker = blocker(blockerId, null);
        requireReadAccess(blocker);
        return histories.findByBlockerIdOrderByOccurredAtAsc(blockerId).stream()
                .map(h -> new HistoryResponse(h.getId(), h.getEventType(), h.getActorMemberId(), h.getPreviousValue(), h.getNewValue(), h.getOccurredAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BlockerResponse> assigned(Long teamId, Long memberId) {
        if (!actors.isAdmin() && !Objects.equals(actors.requireMemberForTeam(teamId).getId(), memberId)) {
            throw new org.springframework.security.access.AccessDeniedException("Employees may only view blockers assigned to themselves");
        }
        requireTeamMember(memberId, teamId);
        return blockers.findByTeamIdOrderByLastReportedAtDesc(teamId).stream()
                .filter(b -> Objects.equals(memberId, b.getAssignedMemberId()))
                .map(this::legacyResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<BlockerResponse> overdue(Long teamId) {
        actors.requireAdmin();
        Instant now = clock.instant();
        return blockers.findByTeamIdOrderByLastReportedAtDesc(teamId).stream()
                .filter(b -> b.getResolutionDeadline() != null && b.getResolutionDeadline().isBefore(now) && !closed(b))
                .map(this::legacyResponse).toList();
    }

    private void scheduleAssignmentDm(Long blockerId, Long teamId, Long assigneeId, String assignerName) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                try {
                    Blocker blocker = blockers.findById(blockerId).orElseThrow();
                    Member assignee = members.findByIdAndTeamId(assigneeId, teamId).orElseThrow();
                    Team team = teams.findById(teamId).orElseThrow();
                    String severity = analyses.findTopByBlockerIdOrderByAnalyzedAtDesc(blockerId)
                            .map(BlockerAiAnalysis::getSeverity).orElse("Not analyzed");
                    String deadline = blocker.getResolutionDeadline() == null ? "Not set" : blocker.getResolutionDeadline().toString();
                    String message = "Blocker assigned: " + blocker.getDescription()
                            + "\nSeverity: " + severity + "\nDeadline: " + deadline
                            + "\nAssigned by: " + assignerName;
                    if (assignee.getSlackUserId() == null || assignee.getSlackUserId().isBlank()) {
                        log.warn("Blocker {} was assigned to member {}, but no Slack DM was sent because their Slack user ID is missing",
                                blockerId, assigneeId);
                        return;
                    }
                    notifications.sendPersonalMessage(team.getSlackBotToken(), assignee.getSlackUserId(), message);
                } catch (Exception e) {
                    log.error("Blocker {} was assigned, but Slack DM delivery failed", blockerId, e);
                }
            }
        });
    }

    private boolean validTransition(Blocker.LifecycleStatus from, Blocker.LifecycleStatus to) {
        return switch (from) {
            case OPEN -> to == Blocker.LifecycleStatus.ASSIGNED;
            case ASSIGNED -> to == Blocker.LifecycleStatus.IN_PROGRESS || to == Blocker.LifecycleStatus.BLOCKED;
            case IN_PROGRESS -> to == Blocker.LifecycleStatus.BLOCKED;
            case BLOCKED -> to == Blocker.LifecycleStatus.IN_PROGRESS;
            case RESOLVED -> to == Blocker.LifecycleStatus.CLOSED;
            case CLOSED -> false;
        };
    }

    private boolean closed(Blocker blocker) {
        return blocker.getLifecycleStatus() == Blocker.LifecycleStatus.RESOLVED
                || blocker.getLifecycleStatus() == Blocker.LifecycleStatus.CLOSED;
    }
    private void validateFuture(Instant value) {
        if (value != null && !value.isAfter(clock.instant())) throw new ValidationException("Deadline must be in the future");
    }
    private Blocker blocker(Long id, Long teamId) {
        Blocker blocker = blockers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Blocker not found"));
        if (teamId != null && !teamId(blocker).equals(teamId)) throw new ResourceNotFoundException("Blocker not found");
        return blocker;
    }
    private Long teamId(Blocker blocker) {
        return standups.findById(blocker.getStandupId()).orElseThrow(() -> new ResourceNotFoundException("Blocker not found")).getTeamId();
    }
    private Member requireTeamMember(Long id, Long teamId) {
        return members.findByIdAndTeamId(id, teamId).orElseThrow(() -> new ResourceNotFoundException("Team member not found"));
    }
    private void requireAssigned(Member actor, Blocker blocker) {
        if (!Objects.equals(actor.getId(), blocker.getAssignedMemberId())) {
            throw new org.springframework.security.access.AccessDeniedException("Only the assigned developer can perform this action");
        }
        requireTeamMember(actor.getId(), teamId(blocker));
    }
    private void requireReadAccess(Blocker blocker) {
        if (actors.isAdmin()) return;
        requireAssigned(actors.requireMemberForTeam(teamId(blocker)), blocker);
    }
    private void history(Blocker b, String type, Long actor, String previous, String next) {
        BlockerHistory h = new BlockerHistory(); h.setBlockerId(b.getId()); h.setEventType(type); h.setActorMemberId(actor); h.setPreviousValue(previous); h.setNewValue(next); h.setOccurredAt(clock.instant()); histories.save(h);
    }
    private String value(Object value) { return value == null ? null : value.toString(); }
    private LifecycleResponse response(Blocker b) {
        return new LifecycleResponse(b.getId(), b.getAssignedMemberId(), b.getAssignedByMemberId(), b.getAssignedAt(), b.getResolutionDeadline(), Status.valueOf(b.getLifecycleStatus().name()), b.getResolutionDescription(), b.getResolutionNotes(), b.getResolvedByMemberId(), b.getResolvedAt());
    }
    private BlockerResponse legacyResponse(Blocker b) {
        return BlockerResponse.from(b);
    }
}
