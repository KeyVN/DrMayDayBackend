package com.example.drmayday.common.security;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Utility for extracting the currently authenticated user from the security context.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static UserPrincipal getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() 
                || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new AppException(ErrorCode.USER_NOT_AUTHENTICATED);
        }
        return (UserPrincipal) authentication.getPrincipal();
    }

    public static Long getCurrentUserId() {
        return getCurrentUser().getUserId();
    }

    public static Long getCurrentPersonId() {
        UserPrincipal principal = getCurrentUser();
        if (principal.getPersonId() == null) {
            throw new AppException(ErrorCode.USER_NOT_AUTHENTICATED);
        }
        return principal.getPersonId();
    }

    public static String getCurrentUserPhone() {
        return getCurrentUser().getPhone();
    }

    public static String getCurrentUserRole() {
        return getCurrentUser().getRoleName();
    }

    public static boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        String targetAuthority = role.startsWith("ROLE_") ? role : "ROLE_" + role.toUpperCase();
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equalsIgnoreCase(targetAuthority));
    }
}
