package com.example.standupbot.intelligence;

import com.example.standupbot.dto.MemberResponse;
import com.example.standupbot.entity.Blocker;
import com.example.standupbot.repository.BlockerRepository;
import com.example.standupbot.service.MemberService;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MemberServiceSkillsDirectoryTest {
    @Test void mapsExistingMemberSkillsAndCountsOpenAssignedWork() {
        MemberService members = mock(MemberService.class);
        BlockerRepository blockers = mock(BlockerRepository.class);
        MemberResponse alex = new MemberResponse(); alex.setId(12L); alex.setName("Alex"); alex.setSkills(List.of("Java", "PostgreSQL"));
        MemberResponse sam = new MemberResponse(); sam.setId(13L); sam.setName("Sam"); sam.setSkills(null);
        when(members.getAllMembers(4L)).thenReturn(List.of(alex, sam));
        Blocker open = new Blocker(); open.setAssignedMemberId(12L); open.setLifecycleStatus(Blocker.LifecycleStatus.IN_PROGRESS);
        Blocker resolved = new Blocker(); resolved.setAssignedMemberId(12L); resolved.setLifecycleStatus(Blocker.LifecycleStatus.RESOLVED);
        when(blockers.findByTeamIdOrderByLastReportedAtDesc(4L)).thenReturn(List.of(open, resolved));

        var profiles = new MemberServiceSkillsDirectory(members, blockers).listTeamMembers(4L);

        assertEquals(List.of("Java", "PostgreSQL"), profiles.get(0).skills());
        assertEquals(1, profiles.get(0).openBlockerCount());
        assertEquals(List.of(), profiles.get(1).skills());
        assertEquals(0, profiles.get(1).openBlockerCount());
    }
}
