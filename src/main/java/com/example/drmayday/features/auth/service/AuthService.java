package com.example.drmayday.features.auth.service;

import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordResponse;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.RefreshTokenRequest;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.dto.SignupRequest;

public interface AuthService {
    /**
     * AUTH_SIGNUP - Registers a patient account in one transaction and issues JWT access and refresh tokens.
     */
    LoginResponse signup(SignupRequest request);

    /**
     * AUTH_LOGIN - Accepts a username, phone number, or email and password, verifies an active account, and issues tokens.
     */
    LoginResponse login(LoginRequest request);

    /**
     * AUTH_REFRESH - Validates and rotates a refresh token, issuing a new access and refresh token pair.
     */
    LoginResponse refreshToken(RefreshTokenRequest request);

    /**
     * AUTH_LOGOUT - Invalidates the supplied bearer token.
     */
    void logout(String authorizationHeader);

    /**
     * AUTH_LOGOUT - Invalidates the supplied bearer token and optional refresh token.
     */
    default void logout(String authorizationHeader, String refreshToken) {
        logout(authorizationHeader);
    }

    /**
     * AUTH_FORGOT_PASSWORD - Starts recovery by phone or email, sends an OTP via SMS/Email/fallback without revealing account existence.
     */
    ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request);

    /**
     * AUTH_RESET_PASSWORD - Validates a one-time reset token and updates the password for the associated account.
     */
    void resetPassword(ResetPasswordRequest request);

    /**
     * AUTH_CHANGE_PASSWORD - Verifies the current password and updates the authenticated account's password.
     */
    void changePassword(String authorizationHeader, ChangePasswordRequest request);
}
