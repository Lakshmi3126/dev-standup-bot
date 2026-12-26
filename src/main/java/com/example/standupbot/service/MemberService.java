package com.example.standupbot.service;

import com.example.standupbot.dto.CreateMemberRequest;
import com.example.standupbot.dto.MemberResponse;
import com.example.standupbot.dto.UpdateMemberRequest;
import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.Team;
import com.example.standupbot.exception.ConflictException;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.repository.MemberRepository;
import com.example.standupbot.repository.TeamRepository;
import com.example.standupbot.repository.UserAccountRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class MemberService {

    private final MemberRepository memberRepository;
    private final TeamRepository teamRepository;
    private final UserAccountRepository userAccountRepository;

    public MemberService(
            MemberRepository memberRepository,
            TeamRepository teamRepository,
            UserAccountRepository userAccountRepository) {
        this.memberRepository = memberRepository;
        this.teamRepository = teamRepository;
        this.userAccountRepository = userAccountRepository;
    }

    // CREATE MEMBER
    public MemberResponse createMember(
            Long teamId,
            CreateMemberRequest request) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Team not found with id: " + teamId
                        ));

        if (memberRepository.existsByTeamIdAndEmail(
                teamId, request.getEmail())) {

            throw new ConflictException(
                    "Member with email already exists in this team: "
                            + request.getEmail()
            );
        }

        Member member = new Member();
        member.setTeam(team);
        member.setName(request.getName());
        member.setEmail(request.getEmail());
        member.setRole(request.getRole());
        userAccountRepository.findByEmailIgnoreCase(request.getEmail()).ifPresent(member::setUserAccount);
        member.setSlackUserId(request.getSlackUserId());
        member.setCreatedAt(LocalDateTime.now());
        member.setSkills(normalizeSkills(request.getSkills()));

        Member savedMember = memberRepository.save(member);

        return toResponse(savedMember);
    }

    // GET ALL MEMBERS OF A TEAM
    @Transactional(readOnly = true)
    public List<MemberResponse> getAllMembers(Long teamId) {

        validateTeamExists(teamId);

        return memberRepository.findByTeamId(teamId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // GET ONE MEMBER
    @Transactional(readOnly = true)
    public MemberResponse getMemberById(
            Long teamId,
            Long memberId) {

        return memberRepository
                .findByIdAndTeamId(memberId, teamId)
                .map(this::toResponse)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Member not found with id: " + memberId
                        ));
    }

    // UPDATE MEMBER
    public MemberResponse updateMember(
            Long teamId,
            Long memberId,
            UpdateMemberRequest request) {

        Member member = memberRepository
                .findByIdAndTeamId(memberId, teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Member not found with id: " + memberId
                        ));

        if (memberRepository.existsByTeamIdAndEmailAndIdNot(
                teamId, request.getEmail(), memberId)) {

            throw new ConflictException(
                    "Member with email already exists in this team: "
                            + request.getEmail()
            );
        }

        member.setName(request.getName());
        member.setEmail(request.getEmail());
        member.setRole(member.getRole());
        member.setUserAccount(userAccountRepository.findByEmailIgnoreCase(request.getEmail()).orElse(null));
        member.setSlackUserId(request.getSlackUserId());
        member.setSkills(normalizeSkills(request.getSkills()));

        Member updatedMember = memberRepository.save(member);

        return toResponse(updatedMember);
    }

    // DELETE MEMBER
    public void deleteMember(Long teamId, Long memberId) {

        Member member = memberRepository
                .findByIdAndTeamId(memberId, teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Member not found with id: " + memberId
                        ));

        memberRepository.delete(member);
    }

    // VALIDATE TEAM
    private void validateTeamExists(Long teamId) {

        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException(
                    "Team not found with id: " + teamId
            );
        }
    }

    // REMOVE EXTRA SPACES AND DUPLICATE SKILLS
    private Set<String> normalizeSkills(List<String> skills) {

        Set<String> normalizedSkills = new LinkedHashSet<>();

        if (skills != null) {
            for (String skill : skills) {
                if (skill != null && !skill.isBlank()) {
                    normalizedSkills.add(skill.trim());
                }
            }
        }

        return normalizedSkills;
    }

    // ENTITY -> RESPONSE DTO
    private MemberResponse toResponse(Member member) {

        MemberResponse response = new MemberResponse();

        response.setId(member.getId());
        response.setTeamId(member.getTeam().getId());
        response.setName(member.getName());
        response.setEmail(member.getEmail());
        response.setSlackUserId(member.getSlackUserId());
        response.setSkills(member.getSkills().stream().toList());

        return response;
    }
}
