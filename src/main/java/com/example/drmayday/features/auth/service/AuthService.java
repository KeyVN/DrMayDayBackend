package com.example.drmayday.features.auth.service;

import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;

public interface AuthService {
    /**
     * AUTH_LOGIN - Checks that the account is active, authenticates the password, and issues a JWT session token.
     */
    LoginResponse login(LoginRequest request);

    /**
     * AUTH_LOGOUT - Ends the user's session on the current device.
     */
    void logout(String authorizationHeader);

    /**
     * AUTH_FORGOT_PASSWORD - Creates and sends a recovery code for the account identified by phone number.
     */
    void forgotPassword(ForgotPasswordRequest request);

    /**
     * AUTH_RESET_PASSWORD - Validates the recovery code and sets a new password.
     */
    void resetPassword(ResetPasswordRequest request);

    /**
     * AUTH_CHANGE_PASSWORD - Updates the password hash for the authenticated user.
     */
    void changePassword(String authorizationHeader, ChangePasswordRequest request);
}
