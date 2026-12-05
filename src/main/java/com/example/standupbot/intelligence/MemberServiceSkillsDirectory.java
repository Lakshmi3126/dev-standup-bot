package com.example.standupbot.intelligence;

import com.example.standupbot.repository.BlockerRepository;
import com.example.standupbot.service.MemberService;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Bridges the existing Member Management API/service to blocker matching. */
public class MemberServiceSkillsDirectory implements MemberSkillsDirectory {
    private final MemberService memberService;
    private final BlockerRepository blockerRepository;

    public MemberServiceSkillsDirectory(
            MemberService memberService,
            BlockerRepository blockerRepository) {
        this.memberService = memberService;
        this.blockerRepository = blockerRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberSkills> listTeamMembers(Long teamId) {
        List<Long> assignedOpenCounts = blockerRepository
                .findByTeamIdOrderByLastReportedAtDesc(teamId)
                .stream()
                .filter(b -> b.getAssignedMemberId() != null)
                .filter(b -> b.getLifecycleStatus() != null
                        && b.getLifecycleStatus() != com.example.standupbot.entity.Blocker.LifecycleStatus.RESOLVED
                        && b.getLifecycleStatus() != com.example.standupbot.entity.Blocker.LifecycleStatus.CLOSED)
                .map(b -> b.getAssignedMemberId())
                .toList();

        return memberService.getAllMembers(teamId).stream()
                .map(member -> new MemberSkills(
                        member.getId(),
                        member.getName(),
                        member.getSkills() == null ? List.of() : member.getSkills(),
                        (int) assignedOpenCounts.stream()
                                .filter(member.getId()::equals)
                                .count()))
                .toList();
    }
}
