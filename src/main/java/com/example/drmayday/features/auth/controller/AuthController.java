package com.example.drmayday.features.auth.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordResponse;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.LogoutRequest;
import com.example.drmayday.features.auth.dto.RefreshTokenRequest;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.dto.SignupRequest;
import com.example.drmayday.features.auth.service.AuthService;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Controller for authentication and password management.
 * Handles AUTH_SIGNUP, AUTH_LOGIN, AUTH_REFRESH, AUTH_LOGOUT, AUTH_FORGOT_PASSWORD, AUTH_RESET_PASSWORD, and AUTH_CHANGE_PASSWORD.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * AUTH_SIGNUP - Registers a patient account in one transaction and issues JWT access and refresh tokens.
     *
     * @param request Patient registration details
     * @return The authentication tokens and created user information
     */
    @PostMapping("/signup")
    public ResponseEntity<BaseResponse<LoginResponse>> signup(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(authService.signup(request)));
    }

    /**
     * AUTH_LOGIN - Accepts a username, phone number, or email and password, verifies an active account, and issues tokens.
     *
     * @param request Login identifier and password
     * @return The authentication tokens and user information
     */
    @PostMapping("/login")
    public ResponseEntity<BaseResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(authService.login(request)));
    }

    /**
     * AUTH_REFRESH - Validates and rotates a refresh token, returning a fresh access and refresh token pair.
     *
     * @param request Refresh token payload
     * @return The rotated authentication tokens and user information
     */
    @PostMapping("/refresh")
    public ResponseEntity<BaseResponse<LoginResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(authService.refreshToken(request)));
    }

    /**
     * AUTH_LOGOUT - Invalidates the supplied bearer token and optional refresh token.
     *
     * @param authorizationHeader Current bearer token
     * @param request Optional body carrying {@code refresh_token}
     * @return A success response
     */
    @PostMapping("/logout")
    public ResponseEntity<BaseResponse<Void>> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody(required = false) LogoutRequest request) {
        if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
            authService.logout(authorizationHeader, request.refreshToken());
        } else {
            authService.logout(authorizationHeader);
        }
        return ResponseEntity.ok(BaseResponse.success("Đăng xuất thành công", null));
    }

    /**
     * AUTH_FORGOT_PASSWORD - Starts recovery for a 10-digit phone number or email, sends a code without revealing account existence, and limits requests to five per 15 minutes.
     *
     * @param request Phone number or email to receive password recovery instructions
     * @return A response confirming that recovery instructions were sent (plus {@code dev_otp} only in non-prod when enabled)
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<BaseResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        ForgotPasswordResponse response = authService.forgotPassword(request);
        return ResponseEntity.ok(BaseResponse.success("Đã gửi hướng dẫn khôi phục mật khẩu", response));
    }

    /**
     * AUTH_RESET_PASSWORD - Validates a one-time reset token and updates the password for the associated account.
     *
     * @param request Phone number or email, reset token, new password, and confirmation
     * @return A response confirming that the password was reset
     */
    @PostMapping("/reset-password")
    public ResponseEntity<BaseResponse<Map<String, Object>>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(BaseResponse.success("Đặt lại mật khẩu thành công", Map.of()));
    }

    /**
     * AUTH_CHANGE_PASSWORD - Verifies the current password and updates the authenticated account's password.
     *
     * @param authorizationHeader Current bearer token
     * @param request Current password, new password, and confirmation
     * @return A response confirming that the password was changed
     */
    @PutMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<Void>> changePassword(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(authorizationHeader, request);
        return ResponseEntity.ok(BaseResponse.success("Đổi mật khẩu thành công", null));
    }
}
