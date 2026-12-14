package com.example.standupbot.service;

import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.UserAccount;
import com.example.standupbot.entity.UserRole;
import com.example.standupbot.repository.MemberRepository;
import com.example.standupbot.repository.UserAccountRepository;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Resolves the actor from Spring Security and its persisted account/member link. */
@Service
@Transactional(readOnly = true)
public class AuthenticatedActorService {
    private final UserAccountRepository accounts;
    private final MemberRepository members;

    public AuthenticatedActorService(UserAccountRepository accounts, MemberRepository members) {
        this.accounts = accounts;
        this.members = members;
    }

    public UserAccount currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null
                || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new AccessDeniedException("Authentication is required");
        }
        return accounts.findByEmail(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("Authenticated account was not found"));
    }

    public boolean isAdmin() {
        return currentUser().getRole() == UserRole.ADMIN;
    }

    public void requireAdmin() {
        if (!isAdmin()) throw new AccessDeniedException("Administrator role is required");
    }

    public Member requireMemberForTeam(Long teamId) {
        UserAccount user = currentUser();
        List<Member> linkedMembers = members.findByTeamIdAndUserAccount_Id(teamId, user.getId());
        if (linkedMembers.size() != 1) {
            throw new AccessDeniedException("Authenticated account is not linked to exactly one member in this team");
        }
        return linkedMembers.getFirst();
    }

    public Member requireAdminMemberForTeam(Long teamId) {
        requireAdmin();
        return requireMemberForTeam(teamId);
    }
}
