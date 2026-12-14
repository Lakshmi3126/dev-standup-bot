package com.example.standupbot.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.standupbot.dto.BlockerLifecycleDtos.StatusRequest;
import com.example.standupbot.dto.BlockerLifecycleDtos.Status;
import com.example.standupbot.entity.Blocker;
import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.Standup;
import com.example.standupbot.entity.UserAccount;
import com.example.standupbot.entity.UserRole;
import com.example.standupbot.notification.NotificationService;
import com.example.standupbot.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class BlockerLifecycleIdentityTest {
    @Mock BlockerRepository blockers;
    @Mock StandupRepository standups;
    @Mock MemberRepository members;
    @Mock TeamRepository teams;
    @Mock BlockerHistoryRepository histories;
    @Mock BlockerCommentRepository comments;
    @Mock BlockerAiAnalysisRepository analyses;
    @Mock NotificationService notifications;
    @Mock UserAccountRepository accounts;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    private void authenticate(Member linkedMember) {
        UserAccount account = new UserAccount();
        account.setId(31L);
        account.setEmail("employee@example.com");
        account.setRole(UserRole.EMPLOYEE);
        when(accounts.findByEmail("employee@example.com")).thenReturn(Optional.of(account));
        when(members.findByTeamIdAndUserAccount_Id(4L, 31L)).thenReturn(List.of(linkedMember));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("employee@example.com", null,
                        List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))));
    }

    private BlockerLifecycleService service() {
        return new BlockerLifecycleService(blockers, standups, members, teams, histories,
                comments, analyses, notifications, clock,
                new AuthenticatedActorService(accounts, members));
    }

    private Blocker storedBlocker(Long assigneeId) {
        Blocker blocker = new Blocker();
        blocker.setId(1L);
        blocker.setStandupId(2L);
        blocker.setAssignedMemberId(assigneeId);
        blocker.setLifecycleStatus(Blocker.LifecycleStatus.ASSIGNED);
        when(blockers.findById(1L)).thenReturn(Optional.of(blocker));
        Standup standup = new Standup();
        standup.setTeamId(4L);
        when(standups.findById(2L)).thenReturn(Optional.of(standup));
        return blocker;
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void forgedBodyActorIsIgnoredAndHistoryUsesAuthenticatedMember() throws Exception {
        Member linkedMember = new Member();
        linkedMember.setId(5L);
        authenticate(linkedMember);
        storedBlocker(5L);
        when(members.findByIdAndTeamId(5L, 4L)).thenReturn(Optional.of(linkedMember));
        StatusRequest request = new ObjectMapper().readValue("""
                {"status":"IN_PROGRESS", "actorMemberId":999}
                """, StatusRequest.class);

        var response = service().status(1L, request);

        assertEquals(Blocker.LifecycleStatus.IN_PROGRESS.name(), response.status().name());
        verify(histories).save(argThat(history -> history.getActorMemberId().equals(5L)));
    }

    @Test
    void employeeCannotUpdateBlockerAssignedToSomeoneElse() {
        Member linkedMember = new Member();
        linkedMember.setId(5L);
        authenticate(linkedMember);
        storedBlocker(6L);

        assertThrows(AccessDeniedException.class,
                () -> service().status(1L, new StatusRequest(Status.IN_PROGRESS)));
        verify(blockers, never()).save(any());
        verifyNoInteractions(histories);
    }
}
