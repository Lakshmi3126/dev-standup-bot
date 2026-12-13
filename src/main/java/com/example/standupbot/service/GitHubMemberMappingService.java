package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubMemberMappingRequest;
import com.example.standupbot.entity.Member;
import com.example.standupbot.exception.ConflictException;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.repository.MemberRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GitHubMemberMappingService {

    private final MemberRepository memberRepository;

    public GitHubMemberMappingService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Transactional
    public void mapGithubAccount(
            Long teamId,
            Long memberId,
            GitHubMemberMappingRequest request
    ) {
        Member member = memberRepository
                .findByIdAndTeamId(memberId, teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Member not found in this team"
                        )
                );

        boolean alreadyMapped =
                memberRepository.existsByTeamIdAndGithubUserIdAndIdNot(
                        teamId,
                        request.githubUserId(),
                        memberId
                );

        if (alreadyMapped) {
            throw new ConflictException(
                    "This GitHub account is already mapped to another team member"
            );
        }

        member.setGithubUserId(request.githubUserId());
        member.setGithubUsername(request.githubUsername().trim());

        memberRepository.save(member);
    }
}