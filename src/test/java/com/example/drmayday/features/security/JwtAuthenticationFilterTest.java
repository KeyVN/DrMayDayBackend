package com.example.drmayday.features.security;

import com.example.drmayday.common.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    @AfterEach
    void clearSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("[Happy Path] Valid JWT includes person_id in authenticated principal")
    void doFilter_validToken_preservesPersonIdClaim() throws Exception {
        JwtTokenProvider tokenProvider = mock(JwtTokenProvider.class);
        Claims claims = mock(Claims.class);
        when(tokenProvider.parseAndValidateClaims("valid-token")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("7");
        when(claims.get("person_id")).thenReturn(42L);
        when(claims.get("phone", String.class)).thenReturn("0900000001");
        when(claims.get("role", String.class)).thenReturn("admin");

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(tokenProvider);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer valid-token");
        filter.doFilter(request, new MockHttpServletResponse(), mock(FilterChain.class));

        Object principal = org.springframework.security.core.context.SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();
        assertThat(principal).isInstanceOf(UserPrincipal.class);
        assertThat(((UserPrincipal) principal).getPersonId()).isEqualTo(42L);
    }
}
