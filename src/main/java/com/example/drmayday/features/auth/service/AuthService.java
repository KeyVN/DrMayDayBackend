package com.example.drmayday.features.auth.service;

import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.dto.SignupRequest;

public interface AuthService {
    /**
     * AUTH_SIGNUP - Registers a patient account in one transaction and issues a JWT access token.
     */
    LoginResponse signup(SignupRequest request);

    /**
     * AUTH_LOGIN - Accepts a username or phone number and password, verifies an active account, and issues a JWT access token.
     */
    LoginResponse login(LoginRequest request);

    /**
     * AUTH_LOGOUT - Invalidates the supplied bearer token.
     */
    void logout(String authorizationHeader);

    /**
     * AUTH_FORGOT_PASSWORD - Starts recovery for a 10-digit phone number, sends a code without revealing account existence, and limits requests to five per 15 minutes.
     */
    void forgotPassword(ForgotPasswordRequest request);

    /**
     * AUTH_RESET_PASSWORD - Validates a one-time reset token and updates the password for the associated account.
     */
    void resetPassword(ResetPasswordRequest request);

    /**
     * AUTH_CHANGE_PASSWORD - Verifies the current password and updates the authenticated account's password.
     */
    void changePassword(String authorizationHeader, ChangePasswordRequest request);
}
