package com.example.standupbot.service;

import com.example.standupbot.dto.BlockerLifecycleDtos.*;
import com.example.standupbot.entity.*;
import com.example.standupbot.exception.ValidationException;
import com.example.standupbot.notification.NotificationService;
import com.example.standupbot.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.*;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class BlockerLifecycleServiceTest {
    @Mock BlockerRepository blockers;
    @Mock StandupRepository standups;
    @Mock MemberRepository members;
    @Mock TeamRepository teams;
    @Mock BlockerHistoryRepository history;
    @Mock BlockerCommentRepository comments;
    @Mock BlockerAiAnalysisRepository analyses;
    @Mock NotificationService notifications;
    @Mock AuthenticatedActorService actors;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC);

    private BlockerLifecycleService service() {
        return new BlockerLifecycleService(blockers, standups, members, teams, history, comments,
                analyses, notifications, clock, actors);
    }

    private Blocker blocker(Blocker.LifecycleStatus status) {
        Blocker b = new Blocker(); b.setId(1L); b.setStandupId(2L); b.setDescription("DB connection");
        b.setAssignedMemberId(5L); b.setLifecycleStatus(status); return b;
    }

    private void findBlocker(Blocker b) {
        when(blockers.findById(1L)).thenReturn(Optional.of(b));
        Standup s = new Standup(); s.setTeamId(4L);
        when(standups.findById(2L)).thenReturn(Optional.of(s));
    }

    @Test void assignedDeveloperCanAdvanceStatusAndItIsRecorded() {
        Blocker b = blocker(Blocker.LifecycleStatus.ASSIGNED); findBlocker(b);
        when(actors.requireMemberForTeam(4L)).thenReturn(member(5L));
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(member(5L)));
        var response = service().status(1L, new StatusRequest(Status.IN_PROGRESS));
        assertEquals(Status.IN_PROGRESS, response.status());
        assertEquals(Blocker.Status.ACTIVE, b.getStatus());
        verify(history).save(argThat(h -> h.getEventType().equals("STATUS_CHANGED")
                && h.getPreviousValue().equals("ASSIGNED") && h.getNewValue().equals("IN_PROGRESS")
                && h.getActorMemberId().equals(5L)));
    }

    @Test void invalidTransitionIsRejected() {
        Blocker b = blocker(Blocker.LifecycleStatus.OPEN); findBlocker(b);
        when(actors.requireMemberForTeam(4L)).thenReturn(member(5L));
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(member(5L)));
        assertThrows(ValidationException.class,
                () -> service().status(1L, new StatusRequest(Status.CLOSED)));
        verify(blockers, never()).save(any());
    }

    @Test void resolveStoresDetailsAndStatus() {
        Blocker b = blocker(Blocker.LifecycleStatus.IN_PROGRESS); findBlocker(b);
        when(actors.requireMemberForTeam(4L)).thenReturn(member(5L));
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(member(5L)));
        var response = service().resolve(1L, new ResolveRequest("Updated JDBC URL", "Verified in staging"));
        assertEquals(Status.RESOLVED, response.status());
        assertEquals("Updated JDBC URL", response.resolutionDescription());
        assertEquals(5L, response.resolvedByMemberId());
        assertEquals(clock.instant(), response.resolvedAt());
        assertEquals(Blocker.Status.RESOLVED, b.getStatus());
        verify(history).save(argThat(h -> h.getEventType().equals("RESOLVED")
                && h.getActorMemberId().equals(5L)));
    }

    @Test void employeeCannotActOnBlockerAssignedToAnotherMember() {
        Blocker b = blocker(Blocker.LifecycleStatus.ASSIGNED);
        b.setAssignedMemberId(5L);
        findBlocker(b);
        when(actors.requireMemberForTeam(4L)).thenReturn(member(6L));

        assertThrows(AccessDeniedException.class,
                () -> service().status(1L, new StatusRequest(Status.IN_PROGRESS)));
        verify(blockers, never()).save(any());
        verifyNoInteractions(history);
    }

    @Test void assignedEmployeeCommentUsesAuthenticatedMemberForCommentAndAudit() {
        Blocker b = blocker(Blocker.LifecycleStatus.ASSIGNED);
        b.setAssignedMemberId(5L);
        findBlocker(b);
        when(actors.requireMemberForTeam(4L)).thenReturn(member(5L));
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(member(5L)));
        when(comments.save(any())).thenAnswer(invocation -> {
            BlockerComment comment = invocation.getArgument(0);
            ReflectionTestUtils.setField(comment, "id", 88L);
            return comment;
        });

        var response = service().addComment(1L, new CommentRequest("Investigated the network policy"));

        assertEquals(5L, response.authorMemberId());
        verify(history).save(argThat(h -> h.getEventType().equals("COMMENT_ADDED")
                && h.getActorMemberId().equals(5L)));
    }

    @Test void teamMemberOtherThanAssigneeCanSetDeadlineAndItIsRecorded() {
        Blocker b = blocker(Blocker.LifecycleStatus.ASSIGNED); findBlocker(b);
        when(actors.requireAdminMemberForTeam(4L)).thenReturn(member(6L));
        Instant deadline = clock.instant().plus(Duration.ofDays(1));

        var response = service().deadline(1L, new DeadlineRequest(deadline));

        assertEquals(deadline, response.deadline());
        verify(blockers).save(b);
        verify(history).save(argThat(h -> h.getEventType().equals("DEADLINE_SET")
                && h.getActorMemberId().equals(6L)));
    }

    @Test void assignedDeveloperCannotChangeDeadline() {
        Blocker b = blocker(Blocker.LifecycleStatus.ASSIGNED); findBlocker(b);
        when(actors.requireAdminMemberForTeam(4L)).thenReturn(member(5L));

        assertThrows(ValidationException.class,
                () -> service().deadline(1L, new DeadlineRequest(clock.instant().plus(Duration.ofDays(1)))));

        verify(blockers, never()).save(any());
        verifyNoInteractions(history);
    }

    @Test void assignedDeveloperCannotChangeDeadlineThroughAssignmentRequest() {
        Blocker b = blocker(Blocker.LifecycleStatus.ASSIGNED); findBlocker(b);
        when(actors.requireAdminMemberForTeam(4L)).thenReturn(member(5L));
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(member(5L)));
        Instant previousDeadline = clock.instant().plus(Duration.ofDays(2));
        b.setResolutionDeadline(previousDeadline);

        assertThrows(ValidationException.class,
                () -> service().assign(4L, 1L,
                        new AssignRequest(5L, clock.instant().plus(Duration.ofDays(3)))));

        verify(blockers, never()).saveAndFlush(any());
    }

    @Test void assignmentCommitsBeforeSlackDmAndKeepsDbUpdateOnDeliveryFailure() {
        Blocker b = blocker(Blocker.LifecycleStatus.OPEN); b.setAssignedMemberId(null); b.setAssignedByMemberId(null);
        when(blockers.findById(1L)).thenReturn(Optional.of(b));
        Standup s = new Standup(); s.setTeamId(4L); when(standups.findById(2L)).thenReturn(Optional.of(s));
        Member lead = new Member(); lead.setId(6L); lead.setName("Lead");
        when(actors.requireAdminMemberForTeam(4L)).thenReturn(lead);
        Member assignee = new Member(); assignee.setId(5L); assignee.setSlackUserId("U5");
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(assignee));
        when(blockers.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(teams.findById(4L)).thenReturn(Optional.of(team()));
        when(analyses.findTopByBlockerIdOrderByAnalyzedAtDesc(1L)).thenReturn(Optional.empty());
        doThrow(new RuntimeException("Slack unavailable")).when(notifications)
                .sendPersonalMessage(eq("bot-token"), eq("U5"), anyString());
        TransactionSynchronizationManager.initSynchronization();
        try {
            service().assign(4L, 1L, new AssignRequest(5L, null));
            verify(notifications, never()).sendPersonalMessage(anyString(), anyString(), anyString());
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) sync.afterCommit();
            verify(notifications).sendPersonalMessage(eq("bot-token"), eq("U5"), contains("Severity: Not analyzed"));
            assertEquals(5L, b.getAssignedMemberId());
            verify(history).save(argThat(h -> h.getEventType().equals("ASSIGNED")
                    && h.getActorMemberId().equals(6L)));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test void missingSlackUserIdLogsWarningAndSkipsDm(CapturedOutput output) {
        Blocker b = blocker(Blocker.LifecycleStatus.OPEN);
        b.setAssignedMemberId(null); b.setAssignedByMemberId(null);
        when(blockers.findById(1L)).thenReturn(Optional.of(b));
        Standup s = new Standup(); s.setTeamId(4L);
        when(standups.findById(2L)).thenReturn(Optional.of(s));
        Member lead = new Member(); lead.setId(6L); lead.setName("Lead");
        when(actors.requireAdminMemberForTeam(4L)).thenReturn(lead);
        Member assignee = new Member(); assignee.setId(5L);
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(assignee));
        when(blockers.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(teams.findById(4L)).thenReturn(Optional.of(team()));
        when(analyses.findTopByBlockerIdOrderByAnalyzedAtDesc(1L)).thenReturn(Optional.empty());
        TransactionSynchronizationManager.initSynchronization();
        try {
            service().assign(4L, 1L, new AssignRequest(5L, null));
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) sync.afterCommit();

            assertTrue(output.toString().contains("no Slack DM was sent because their Slack user ID is missing"));
            verifyNoInteractions(notifications);
            assertEquals(5L, b.getAssignedMemberId());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private Member member(Long id) { Member m = new Member(); m.setId(id); return m; }

    private Team team() { Team t = new Team(); t.setSlackBotToken("bot-token"); return t; }
}
