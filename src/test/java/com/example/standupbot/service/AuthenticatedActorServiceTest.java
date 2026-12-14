package com.example.standupbot.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.standupbot.entity.Member;
import com.example.standupbot.entity.UserAccount;
import com.example.standupbot.entity.UserRole;
import com.example.standupbot.repository.MemberRepository;
import com.example.standupbot.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class AuthenticatedActorServiceTest {
    @Mock UserAccountRepository accounts;
    @Mock MemberRepository members;

    private AuthenticatedActorService service() {
        return new AuthenticatedActorService(accounts, members);
    }

    private UserAccount authenticate(String email, UserRole role) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(email, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
        UserAccount account = new UserAccount();
        account.setId(31L);
        account.setEmail(email);
        account.setRole(role);
        when(accounts.findByEmail(email)).thenReturn(Optional.of(account));
        return account;
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void resolvesMemberThroughPersistedAccountLinkForAuthenticatedPrincipal() {
        authenticate("employee@example.com", UserRole.EMPLOYEE);
        Member actualMember = new Member();
        actualMember.setId(71L);
        when(members.findByTeamIdAndUserAccount_Id(4L, 31L)).thenReturn(List.of(actualMember));

        assertSame(actualMember, service().requireMemberForTeam(4L));
        verify(members).findByTeamIdAndUserAccount_Id(4L, 31L);
    }

    @Test
    void employeeCannotPassAdminCheck() {
        authenticate("employee@example.com", UserRole.EMPLOYEE);
        assertThrows(AccessDeniedException.class, () -> service().requireAdmin());
    }

    @Test
    void adminRetainsAdminCapabilityAndUsesItsLinkedTeamMember() {
        authenticate("admin@example.com", UserRole.ADMIN);
        Member adminMember = new Member();
        adminMember.setId(72L);
        when(members.findByTeamIdAndUserAccount_Id(4L, 31L)).thenReturn(List.of(adminMember));

        assertDoesNotThrow(() -> service().requireAdmin());
        assertSame(adminMember, service().requireAdminMemberForTeam(4L));
    }

    @Test
    void lifecycleRequestIgnoresForgedActorMemberId() throws Exception {
        var mapper = new ObjectMapper();
        var request = mapper.readValue("""
                {"status":"IN_PROGRESS", "actorMemberId":999}
                """, com.example.standupbot.dto.BlockerLifecycleDtos.StatusRequest.class);
        assertEquals(com.example.standupbot.dto.BlockerLifecycleDtos.Status.IN_PROGRESS, request.status());
        assertFalse(java.util.Arrays.stream(request.getClass().getRecordComponents())
                .anyMatch(component -> component.getName().equals("actorMemberId")));
    }
}
