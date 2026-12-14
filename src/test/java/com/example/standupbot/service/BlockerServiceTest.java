package com.example.standupbot.service;

import com.example.standupbot.entity.Blocker;
import com.example.standupbot.entity.Standup;
import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.Team;
import com.example.standupbot.repository.BlockerRepository;
import com.example.standupbot.repository.StandupRepository;
import com.example.standupbot.repository.MemberRepository;
import com.example.standupbot.notification.NotificationService;
import com.example.standupbot.notification.SlackMessageFormatter;
import com.example.standupbot.notification.BlockerAlertContent;
import com.example.standupbot.dto.BlockerResponse;
import com.example.standupbot.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.mockito.Mockito.never;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class BlockerServiceTest {

    @Mock
    private BlockerRepository blockerRepository;

    @Mock
    private StandupRepository standupRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SlackMessageFormatter slackMessageFormatter;

    private Clock clock;
    private BlockerService blockerService;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(
                Instant.parse("2026-08-31T04:00:00Z"),
                java.time.ZoneOffset.UTC);

        blockerService = new BlockerService(
                blockerRepository,
                standupRepository,
                memberRepository,
                notificationService,
                slackMessageFormatter,
                clock);
    }

    @Test
    void shouldCreateFirstBlocker() {

        Standup standup = new Standup();
        standup.setId(100L);
        standup.setTeamId(1L);
        standup.setMemberId(10L);
        standup.setStandupDate(LocalDate.of(2026, 8, 31));
        standup.setBlockers("API is broken");
        standup.setSubmittedAt(
                Instant.parse("2026-08-31T04:00:00Z"));

        when(standupRepository
                .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                        1L, 10L, LocalDate.of(2026, 8, 31)))
                .thenReturn(null);

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of());

        blockerService.processStandup(standup);

        ArgumentCaptor<Blocker> captor =
                ArgumentCaptor.forClass(Blocker.class);

        verify(blockerRepository).save(captor.capture());

        Blocker saved = captor.getValue();

        assertEquals(10L, saved.getMemberId());
        assertEquals(100L, saved.getStandupId());
        assertEquals("API is broken", saved.getDescription());
        assertEquals(1, saved.getConsecutiveDays());
        assertEquals(Blocker.Status.ACTIVE, saved.getStatus());
    }

    @Test
    void shouldSendImmediateBlockerAlertForNewBlocker() {

        Standup standup = new Standup();
        standup.setId(100L);
        standup.setTeamId(1L);
        standup.setMemberId(10L);
        standup.setStandupDate(LocalDate.of(2026, 8, 31));
        standup.setBlockers("API is broken");
        standup.setSubmittedAt(
                Instant.parse("2026-08-31T04:00:00Z"));

        Team team = new Team();
        team.setId(1L);
        team.setName("Development Team");
        team.setSlackBotToken("xoxb-test-token");
        team.setSlackChannelId("C_TEST");

        Member member = new Member();
        member.setId(10L);
        member.setName("Lakshmi");
        member.setTeam(team);

        when(standupRepository
                .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                        1L, 10L, LocalDate.of(2026, 8, 31)))
                .thenReturn(null);

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of());

        when(memberRepository.findByIdAndTeamId(10L, 1L))
                .thenReturn(Optional.of(member));

        when(slackMessageFormatter.formatBlockerAlert(
                any(BlockerAlertContent.class)))
                .thenReturn("Blocker alert message");

        blockerService.processStandup(standup);

        verify(blockerRepository).save(any(Blocker.class));

        verify(slackMessageFormatter)
                .formatBlockerAlert(
                        any(BlockerAlertContent.class));

        verify(notificationService)
        .sendChannelMessage(
                "xoxb-test-token",
                "C_TEST",
                "Blocker alert message"
        );
    }

    @Test
    void shouldIncrementStreakForSameBlockerOnNextWorkingDay() {

        Standup previousStandup = new Standup();
        previousStandup.setId(100L);
        previousStandup.setTeamId(1L);
        previousStandup.setMemberId(10L);
        previousStandup.setStandupDate(
                LocalDate.of(2026, 8, 31));
        previousStandup.setBlockers("API is broken");

        Standup currentStandup = new Standup();
        currentStandup.setId(101L);
        currentStandup.setTeamId(1L);
        currentStandup.setMemberId(10L);
        currentStandup.setStandupDate(
                LocalDate.of(2026, 9, 1));
        currentStandup.setBlockers("api is broken");
        currentStandup.setSubmittedAt(
                Instant.parse("2026-09-01T04:00:00Z"));

        Blocker existingBlocker = new Blocker();
        existingBlocker.setMemberId(10L);
        existingBlocker.setStandupId(100L);
        existingBlocker.setDescription("API is broken");
        existingBlocker.setConsecutiveDays(1);
        existingBlocker.setStatus(Blocker.Status.ACTIVE);

        when(standupRepository
                .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                        1L, 10L, LocalDate.of(2026, 9, 1)))
                .thenReturn(previousStandup);

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(existingBlocker));

        blockerService.processStandup(currentStandup);

        verify(blockerRepository).save(existingBlocker);

        assertEquals(2, existingBlocker.getConsecutiveDays());
        assertEquals(Blocker.Status.ACTIVE, existingBlocker.getStatus());
        assertEquals("api is broken", existingBlocker.getDescription());
        assertEquals(101L, existingBlocker.getStandupId());
    }

    @Test
    void shouldResetStreakWhenBlockerChanges() {

        Standup previousStandup = new Standup();
        previousStandup.setId(100L);
        previousStandup.setTeamId(1L);
        previousStandup.setMemberId(10L);
        previousStandup.setStandupDate(
                LocalDate.of(2026, 8, 31));
        previousStandup.setBlockers("API is broken");

        Standup currentStandup = new Standup();
        currentStandup.setId(101L);
        currentStandup.setTeamId(1L);
        currentStandup.setMemberId(10L);
        currentStandup.setStandupDate(
                LocalDate.of(2026, 9, 1));
        currentStandup.setBlockers("Database is down");
        currentStandup.setSubmittedAt(
                Instant.parse("2026-09-01T04:00:00Z"));

        Blocker existingBlocker = new Blocker();
        existingBlocker.setMemberId(10L);
        existingBlocker.setStandupId(100L);
        existingBlocker.setDescription("API is broken");
        existingBlocker.setConsecutiveDays(2);
        existingBlocker.setStatus(Blocker.Status.ACTIVE);

        when(standupRepository
                .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                        1L, 10L, LocalDate.of(2026, 9, 1)))
                .thenReturn(previousStandup);

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(existingBlocker));

        blockerService.processStandup(currentStandup);

        verify(blockerRepository).save(existingBlocker);

        assertEquals(1, existingBlocker.getConsecutiveDays());
        assertEquals(Blocker.Status.ACTIVE, existingBlocker.getStatus());
        assertEquals("Database is down", existingBlocker.getDescription());
        assertEquals(101L, existingBlocker.getStandupId());

        verify(slackMessageFormatter, never())
                .formatUnresolvedBlockerAlert(
                        any(BlockerAlertContent.class));

        verify(notificationService, never())
                .sendChannelMessage(
                        anyString(),
                        anyString(),
                        anyString()
                );
    }

    @Test
    void shouldMarkBlockerUnresolvedAfterThreeConsecutiveDays() {

        Standup previousStandup = new Standup();
        previousStandup.setId(101L);
        previousStandup.setTeamId(1L);
        previousStandup.setMemberId(10L);
        previousStandup.setStandupDate(
                LocalDate.of(2026, 9, 1));
        previousStandup.setBlockers("API is broken");

        Standup currentStandup = new Standup();
        currentStandup.setId(102L);
        currentStandup.setTeamId(1L);
        currentStandup.setMemberId(10L);
        currentStandup.setStandupDate(
                LocalDate.of(2026, 9, 2));
        currentStandup.setBlockers("api is broken");
        currentStandup.setSubmittedAt(
                Instant.parse("2026-09-02T04:00:00Z"));

        Blocker existingBlocker = new Blocker();
        existingBlocker.setMemberId(10L);
        existingBlocker.setStandupId(101L);
        existingBlocker.setDescription("API is broken");
        existingBlocker.setConsecutiveDays(2);
        existingBlocker.setStatus(Blocker.Status.ACTIVE);

        Team team = new Team();
        team.setId(1L);
        team.setName("Development Team");
        team.setSlackBotToken("xoxb-test-token");
        team.setSlackChannelId("C_TEST");
        Member member = new Member();
        member.setId(10L);
        member.setName("Lakshmi");
        member.setTeam(team);

        when(standupRepository
                .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                        1L, 10L, LocalDate.of(2026, 9, 2)))
                .thenReturn(previousStandup);

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(existingBlocker));

        when(memberRepository.findByIdAndTeamId(10L, 1L))
                .thenReturn(Optional.of(member));

        when(slackMessageFormatter.formatUnresolvedBlockerAlert(
                any(BlockerAlertContent.class)))
                .thenReturn("Unresolved blocker alert");

        blockerService.processStandup(currentStandup);

        verify(blockerRepository).save(existingBlocker);

        verify(slackMessageFormatter)
                .formatUnresolvedBlockerAlert(
                        any(BlockerAlertContent.class));

        verify(notificationService)
        .sendChannelMessage(
                "xoxb-test-token",
                "C_TEST",
                "Unresolved blocker alert"
        );

        assertEquals(3, existingBlocker.getConsecutiveDays());
        assertEquals(
                Blocker.Status.UNRESOLVED,
                existingBlocker.getStatus());
        assertEquals(
                "api is broken",
                existingBlocker.getDescription());
        assertEquals(
                102L,
                existingBlocker.getStandupId());
    }

    @Test
    void shouldContinueStreakFromFridayToMonday() {

        Standup previousStandup = new Standup();
        previousStandup.setId(100L);
        previousStandup.setTeamId(1L);
        previousStandup.setMemberId(10L);
        previousStandup.setStandupDate(
                LocalDate.of(2026, 9, 4));
        previousStandup.setBlockers("API is broken");

        Standup currentStandup = new Standup();
        currentStandup.setId(101L);
        currentStandup.setTeamId(1L);
        currentStandup.setMemberId(10L);
        currentStandup.setStandupDate(
                LocalDate.of(2026, 9, 7));
        currentStandup.setBlockers("API is broken");
        currentStandup.setSubmittedAt(
                Instant.parse("2026-09-07T04:00:00Z"));

        Blocker existingBlocker = new Blocker();
        existingBlocker.setMemberId(10L);
        existingBlocker.setStandupId(100L);
        existingBlocker.setDescription("API is broken");
        existingBlocker.setConsecutiveDays(1);
        existingBlocker.setStatus(Blocker.Status.ACTIVE);

        when(standupRepository
                .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                        1L, 10L, LocalDate.of(2026, 9, 7)))
                .thenReturn(previousStandup);

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(existingBlocker));

        blockerService.processStandup(currentStandup);

        verify(blockerRepository).save(existingBlocker);

        assertEquals(2, existingBlocker.getConsecutiveDays());
        assertEquals(Blocker.Status.ACTIVE, existingBlocker.getStatus());
    }

    @Test
    void shouldResetStreakWhenAWorkingDayIsMissed() {

        Standup previousStandup = new Standup();
        previousStandup.setId(100L);
        previousStandup.setTeamId(1L);
        previousStandup.setMemberId(10L);
        previousStandup.setStandupDate(
                LocalDate.of(2026, 8, 31));
        previousStandup.setBlockers("API is broken");

        Standup currentStandup = new Standup();
        currentStandup.setId(101L);
        currentStandup.setTeamId(1L);
        currentStandup.setMemberId(10L);
        currentStandup.setStandupDate(
                LocalDate.of(2026, 9, 2));
        currentStandup.setBlockers("API is broken");
        currentStandup.setSubmittedAt(
                Instant.parse("2026-09-02T04:00:00Z"));

        Blocker existingBlocker = new Blocker();
        existingBlocker.setMemberId(10L);
        existingBlocker.setStandupId(100L);
        existingBlocker.setDescription("API is broken");
        existingBlocker.setConsecutiveDays(2);
        existingBlocker.setStatus(Blocker.Status.ACTIVE);

        when(standupRepository
                .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                        1L, 10L, LocalDate.of(2026, 9, 2)))
                .thenReturn(previousStandup);

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(existingBlocker));

        blockerService.processStandup(currentStandup);

        verify(blockerRepository).save(existingBlocker);

        assertEquals(1, existingBlocker.getConsecutiveDays());
        assertEquals(Blocker.Status.ACTIVE, existingBlocker.getStatus());
    }

    @Test
    void shouldGetMemberBlockers() {

        Member member = new Member();
        member.setId(10L);

        Blocker blocker = new Blocker();
        blocker.setId(100L);
        blocker.setMemberId(10L);
        blocker.setStandupId(50L);
        blocker.setDescription("API is broken");
        blocker.setFirstReportedAt(
                Instant.parse("2026-09-01T04:00:00Z"));
        blocker.setLastReportedAt(
                Instant.parse("2026-09-03T04:00:00Z"));
        blocker.setConsecutiveDays(3);
        blocker.setStatus(Blocker.Status.UNRESOLVED);

        when(memberRepository.findByIdAndTeamId(10L, 1L))
                .thenReturn(Optional.of(member));

        when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(blocker));

        List<BlockerResponse> result =
                blockerService.getMemberBlockers(1L, 10L);

        assertEquals(1, result.size());
        assertEquals(100L, result.get(0).id());
        assertEquals(10L, result.get(0).memberId());
        assertEquals(
                "API is broken",
                result.get(0).description());
        assertEquals(
                3,
                result.get(0).consecutiveDays());
        assertEquals(
                Blocker.Status.UNRESOLVED,
                result.get(0).status());
    }

    @Test
    void shouldGetTeamBlockers() {

        Member member1 = new Member();
        member1.setId(10L);

        Member member2 = new Member();
        member2.setId(20L);

        Blocker blocker1 = new Blocker();
        blocker1.setId(100L);
        blocker1.setMemberId(10L);
        blocker1.setStandupId(50L);
        blocker1.setDescription("API is broken");
        blocker1.setFirstReportedAt(
                Instant.parse("2026-09-01T04:00:00Z"));
        blocker1.setLastReportedAt(
                Instant.parse("2026-09-03T04:00:00Z"));
        blocker1.setConsecutiveDays(3);
        blocker1.setStatus(Blocker.Status.UNRESOLVED);
        blocker1.setLifecycleStatus(Blocker.LifecycleStatus.BLOCKED);
        blocker1.setAssignedMemberId(20L);
        blocker1.setAssignedByMemberId(30L);
        blocker1.setAssignedAt(Instant.parse("2026-09-03T05:00:00Z"));
        blocker1.setResolutionDeadline(Instant.parse("2026-09-05T04:00:00Z"));

        Blocker blocker2 = new Blocker();
        blocker2.setId(101L);
        blocker2.setMemberId(20L);
        blocker2.setStandupId(51L);
        blocker2.setDescription("Database is down");
        blocker2.setFirstReportedAt(
                Instant.parse("2026-09-03T04:00:00Z"));
        blocker2.setLastReportedAt(
                Instant.parse("2026-09-03T04:00:00Z"));
        blocker2.setConsecutiveDays(1);
        blocker2.setStatus(Blocker.Status.ACTIVE);
when(blockerRepository
        .findByTeamIdOrderByLastReportedAtDesc(1L))
        .thenReturn(List.of(blocker1, blocker2));


        List<BlockerResponse> result =
                blockerService.getTeamBlockers(1L);

        assertEquals(2, result.size());
        assertEquals(100L, result.get(0).id());
        assertEquals(101L, result.get(1).id());
        assertEquals(Blocker.LifecycleStatus.BLOCKED, result.get(0).lifecycleStatus());
        assertEquals(20L, result.get(0).assignedMemberId());
        assertEquals(30L, result.get(0).assignedByMemberId());
        assertEquals(Instant.parse("2026-09-03T05:00:00Z"), result.get(0).assignedAt());
        assertEquals(Instant.parse("2026-09-05T04:00:00Z"), result.get(0).deadline());
    }

    
@Test
void shouldIgnoreLeadingAndTrailingWhitespaceWhenMatchingBlocker() {
    Standup previousStandup = new Standup();
    previousStandup.setId(100L);
    previousStandup.setTeamId(1L);
    previousStandup.setMemberId(10L);
    previousStandup.setStandupDate(LocalDate.of(2026, 8, 31));
    previousStandup.setBlockers("API is broken");

    Standup currentStandup = new Standup();
    currentStandup.setId(101L);
    currentStandup.setTeamId(1L);
    currentStandup.setMemberId(10L);
    currentStandup.setStandupDate(LocalDate.of(2026, 9, 1));
    currentStandup.setBlockers("  api is broken  ");
    currentStandup.setSubmittedAt(
            Instant.parse("2026-09-01T04:00:00Z"));

    Blocker existingBlocker = new Blocker();
    existingBlocker.setMemberId(10L);
    existingBlocker.setStandupId(100L);
    existingBlocker.setDescription("API is broken");
    existingBlocker.setConsecutiveDays(1);
    existingBlocker.setStatus(Blocker.Status.ACTIVE);

    when(standupRepository
            .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                    1L, 10L, LocalDate.of(2026, 9, 1)))
            .thenReturn(previousStandup);

    when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(existingBlocker));

    blockerService.processStandup(currentStandup);

    verify(blockerRepository).save(existingBlocker);
    assertEquals(2, existingBlocker.getConsecutiveDays());
    assertEquals("api is broken", existingBlocker.getDescription());
    assertEquals(101L, existingBlocker.getStandupId());
}

@Test
void shouldResolveActiveBlockerWhenStandupHasNoBlocker() {
    Standup standup = new Standup();
    standup.setId(102L);
    standup.setTeamId(1L);
    standup.setMemberId(10L);
    standup.setStandupDate(LocalDate.of(2026, 9, 1));
    standup.setBlockers("   ");

    Blocker activeBlocker = new Blocker();
    activeBlocker.setMemberId(10L);
    activeBlocker.setStandupId(101L);
    activeBlocker.setDescription("API is broken");
    activeBlocker.setConsecutiveDays(2);
    activeBlocker.setStatus(Blocker.Status.ACTIVE);

    when(blockerRepository
        .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
        .thenReturn(List.of(activeBlocker));

    blockerService.processStandup(standup);

    assertEquals(Blocker.Status.RESOLVED, activeBlocker.getStatus());
    verify(blockerRepository).saveAll(List.of(activeBlocker));
    verifyNoInteractions(notificationService);
}

@Test
void shouldNotResolveBlockerFromAnotherTeam() {
    // A standup submitted by a member of Team A, without a blocker.
    Standup standup = new Standup();
    standup.setId(200L);
    standup.setTeamId(1L);
    standup.setMemberId(10L);
    standup.setStandupDate(LocalDate.of(2026, 9, 1));
    standup.setBlockers("");

    // The team-filtered repository returns no blockers for Team A.
    // A blocker belonging to Team B must not be returned here.
    when(blockerRepository
            .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
            .thenReturn(List.of());

    blockerService.processStandup(standup);

    // Nothing should be resolved or saved.
    verify(blockerRepository, never()).save(any(Blocker.class));
}
@Test
void shouldSendNewAlertWhenBlockerChanges() {

    Standup previousStandup = new Standup();
    previousStandup.setStandupDate(LocalDate.of(2026, 8, 31));
    previousStandup.setBlockers("API is broken");

    Standup currentStandup = new Standup();
    currentStandup.setId(101L);
    currentStandup.setTeamId(1L);
    currentStandup.setMemberId(10L);
    currentStandup.setStandupDate(LocalDate.of(2026, 9, 1));
    currentStandup.setBlockers("Database is down");
    currentStandup.setSubmittedAt(
            Instant.parse("2026-09-01T04:00:00Z"));

    Blocker existingBlocker = new Blocker();
    existingBlocker.setMemberId(10L);
    existingBlocker.setDescription("API is broken");
    existingBlocker.setConsecutiveDays(2);
    existingBlocker.setStatus(Blocker.Status.ACTIVE);

    Team team = new Team();
    team.setName("Development Team");
    team.setSlackBotToken("xoxb-test-token");
team.setSlackChannelId("C_TEST");

    Member member = new Member();
    member.setId(10L);
    member.setName("Lakshmi");
    member.setTeam(team);

    when(standupRepository
            .findTopByTeamIdAndMemberIdAndStandupDateLessThanOrderByStandupDateDesc(
                    1L, 10L, LocalDate.of(2026, 9, 1)))
            .thenReturn(previousStandup);

    when(blockerRepository
            .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
            .thenReturn(List.of(existingBlocker));

    when(memberRepository.findByIdAndTeamId(10L, 1L))
            .thenReturn(Optional.of(member));

    when(slackMessageFormatter.formatBlockerAlert(
            any(BlockerAlertContent.class)))
            .thenReturn("New blocker alert");

    blockerService.processStandup(currentStandup);

    assertEquals("Database is down", existingBlocker.getDescription());
    assertEquals(1, existingBlocker.getConsecutiveDays());

    verify(blockerRepository).save(existingBlocker);

    verify(notificationService)
        .sendChannelMessage(
                "xoxb-test-token",
                "C_TEST",
                "New blocker alert"
        );
}
@Test
void shouldResolveAllActiveAndUnresolvedBlockersWhenNoBlockerIsReported() {

    Standup standup = new Standup();
    standup.setTeamId(1L);
    standup.setMemberId(10L);
    standup.setBlockers("");

    Blocker activeBlocker = new Blocker();
    activeBlocker.setStatus(Blocker.Status.ACTIVE);

    Blocker unresolvedBlocker = new Blocker();
    unresolvedBlocker.setStatus(Blocker.Status.UNRESOLVED);

    Blocker resolvedBlocker = new Blocker();
    resolvedBlocker.setStatus(Blocker.Status.RESOLVED);

    when(blockerRepository
            .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(10L, 1L))
            .thenReturn(List.of(
                    activeBlocker,
                    unresolvedBlocker,
                    resolvedBlocker
            ));

    blockerService.processStandup(standup);

    assertEquals(Blocker.Status.RESOLVED, activeBlocker.getStatus());
    assertEquals(Blocker.Status.RESOLVED, unresolvedBlocker.getStatus());
    assertEquals(Blocker.Status.RESOLVED, resolvedBlocker.getStatus());

    verify(blockerRepository).saveAll(List.of(
            activeBlocker,
            unresolvedBlocker
    ));
}
@Test
void shouldThrowResourceNotFoundExceptionForMissingMember() {

    when(memberRepository.findByIdAndTeamId(99L, 1L))
            .thenReturn(Optional.empty());

    assertThrows(
            ResourceNotFoundException.class,
            () -> blockerService.getMemberBlockers(1L, 99L));

    verify(blockerRepository, never())
            .findByMemberIdAndTeamIdOrderByLastReportedAtDesc(
                    99L, 1L);
}

}
