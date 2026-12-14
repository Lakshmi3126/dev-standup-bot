package com.example.standupbot.repository;

import com.example.standupbot.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {

    // Get all members belonging to a particular team.
    List<Member> findByTeamId(Long teamId);

    // Find a member only if they belong to the given team.
    Optional<Member> findByIdAndTeamId(Long memberId, Long teamId);

    List<Member> findByEmailIgnoreCase(String email);

    List<Member> findByTeamIdAndUserAccount_Id(Long teamId, Long userAccountId);

    // Check whether a team has at least one member.
    boolean existsByTeamId(Long teamId);

    // Check whether an email is already used by a member of the team.
    boolean existsByTeamIdAndEmail(Long teamId, String email);

    // Check whether an email is used by another member of the same team.
    boolean existsByTeamIdAndEmailAndIdNot(
            Long teamId,
            String email,
            Long memberId
    );
    boolean existsByTeamIdAndGithubUserIdAndIdNot(
            Long teamId,
            Long githubUserId,
            Long memberId
    );
}
