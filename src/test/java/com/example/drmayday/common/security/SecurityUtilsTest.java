package com.example.drmayday.common.security;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecurityUtilsTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("getCurrentPersonId")
    class GetCurrentPersonIdTests {

        @Test
        @DisplayName("[Happy Path] Trả về personId khi principal có personId")
        void returnsPersonId_whenPresent() {
            UserPrincipal principal = UserPrincipal.create(50L, 9L, "0912345678", "benh_nhan");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

            assertEquals(9L, SecurityUtils.getCurrentPersonId());
        }

        @Test
        @DisplayName("[Exception Path] Báo lỗi chưa xác thực khi principal thiếu personId")
        void throwsUnauthorized_whenPersonIdIsMissing() {
            UserPrincipal principal = UserPrincipal.create(50L, "0912345678", "benh_nhan");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

            AppException ex = assertThrows(AppException.class, SecurityUtils::getCurrentPersonId);
            assertEquals(ErrorCode.USER_NOT_AUTHENTICATED, ex.getErrorCode());
        }
    }
}
