package com.example.drmayday.features.auth.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = AuthControllerTest.TestWebConfiguration.class)
class AuthControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @Import({AuthController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                    .build();
        }
    }

    private static final String BASE_URL = "/api/v1/auth";
    private static final String PHONE = "0912345678";
    private static final String BEARER_TOKEN = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Nested
    @DisplayName("POST /api/v1/auth/login")
    class LoginTests {

        @Test
        @DisplayName("[Happy Path] Phone-number identifier — returns the expanded access-token response")
        void login_validRequest_returnsTokenResponse() throws Exception {
            when(authService.login(new LoginRequest(PHONE, "Password123!")))
                    .thenReturn(new LoginResponse(
                            "signed-token",
                            "Bearer",
                            3600,
                            new LoginResponse.UserInfo(
                                    42L, 9L, "test-user", "Test User", PHONE, 7L, "admin", true)
                    ));

            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"login_identifier":"0912345678","password":"Password123!"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Thành công"))
                    .andExpect(jsonPath("$.data.access_token").value("signed-token"))
                    .andExpect(jsonPath("$.data.token_type").value("Bearer"))
                    .andExpect(jsonPath("$.data.expires_in").value(3600))
                    .andExpect(jsonPath("$.data.user.user_id").value(42))
                    .andExpect(jsonPath("$.data.user.person_id").value(9))
                    .andExpect(jsonPath("$.data.user.username").value("test-user"))
                    .andExpect(jsonPath("$.data.user.full_name").value("Test User"))
                    .andExpect(jsonPath("$.data.user.phone_number").value(PHONE))
                    .andExpect(jsonPath("$.data.user.role_id").value(7))
                    .andExpect(jsonPath("$.data.user.role_name").value("admin"))
                    .andExpect(jsonPath("$.data.user.is_active").value(true));

            verify(authService).login(new LoginRequest(PHONE, "Password123!"));
        }

        @Test
        @DisplayName("[Alternate Path] Username identifier — accepts a username request")
        void login_usernameIdentifier_acceptsRequest() throws Exception {
            when(authService.login(new LoginRequest("test-user", "Password123!")))
                    .thenReturn(new LoginResponse("signed-token", "Bearer", 3600, null));

            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"login_identifier":"test-user","password":"Password123!"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.access_token").value("signed-token"));

            verify(authService).login(new LoginRequest("test-user", "Password123!"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing login identifier — returns required parameter error")
        void login_missingIdentifier_returnsRequiredParameterError() throws Exception {
            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"password":"Password123!"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc"))
                    .andExpect(jsonPath("$.data").doesNotExist());

            verify(authService, never()).login(any(LoginRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing password — returns required parameter error")
        void login_missingPassword_returnsRequiredParameterError() throws Exception {
            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"login_identifier":"0912345678"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc"));

            verify(authService, never()).login(any(LoginRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid credentials — returns generic authentication error")
        void login_invalidCredentials_returnsGenericAuthenticationError() throws Exception {
            when(authService.login(new LoginRequest(PHONE, "wrong-password")))
                    .thenThrow(new AppException(ErrorCode.PASSWORD_INCORRECT));

            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"login_identifier":"0912345678","password":"wrong-password"}
                                    """))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3008"));
        }

        @Test
        @DisplayName("[Exception Path] Service throws unexpected exception — returns standard server error")
        void login_serviceThrows_returnsStandardServerError() throws Exception {
            when(authService.login(new LoginRequest(PHONE, "Password123!")))
                    .thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"login_identifier":"0912345678","password":"Password123!"}
                                    """))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"))
                    .andExpect(jsonPath("$.message").value("Lỗi hệ thống nội bộ"))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }
    }

    @Nested
    @DisplayName("POST /api/v1/auth/logout")
    class LogoutTests {

        @Test
        @DisplayName("[Happy Path] Authorization header provided — forwards header and returns success")
        void logout_authorizationHeaderProvided_forwardsHeaderAndReturnsSuccess() throws Exception {
            mockMvc.perform(post(BASE_URL + "/logout")
                            .header("Authorization", BEARER_TOKEN))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Đăng xuất thành công"))
                    .andExpect(jsonPath("$.data").doesNotExist());

            verify(authService).logout(BEARER_TOKEN);
        }

        @Test
        @DisplayName("[Unhappy Path] Authorization header omitted — returns authentication error")
        void logout_authorizationHeaderOmitted_returnsAuthenticationError() throws Exception {
            doThrow(new AppException(ErrorCode.USER_NOT_AUTHENTICATED))
                    .when(authService).logout(null);

            mockMvc.perform(post(BASE_URL + "/logout"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3003"));

            verify(authService).logout(null);
        }

        @Test
        @DisplayName("[Exception Path] Service throws unexpected exception — returns standard server error")
        void logout_serviceThrows_returnsStandardServerError() throws Exception {
            doThrow(new IllegalStateException("service unavailable"))
                    .when(authService).logout(BEARER_TOKEN);

            mockMvc.perform(post(BASE_URL + "/logout")
                            .header("Authorization", BEARER_TOKEN))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"))
                    .andExpect(jsonPath("$.message").value("Lỗi hệ thống nội bộ"));
        }
    }

    @Nested
    @DisplayName("POST /api/v1/auth/forgot-password")
    class ForgotPasswordTests {

        @Test
        @DisplayName("[Happy Path] Valid phone — returns recovery confirmation")
        void forgotPassword_validPhone_returnsRecoveryConfirmation() throws Exception {
            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"phone_number":"0912345678"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Đã gửi hướng dẫn khôi phục mật khẩu"))
                    .andExpect(jsonPath("$.data").doesNotExist());

            verify(authService).forgotPassword(new ForgotPasswordRequest(PHONE));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid phone — returns validation error without service call")
        void forgotPassword_invalidPhone_returnsValidationErrorWithoutServiceCall() throws Exception {
            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"phone_number":"not-a-phone"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2004"))
                    .andExpect(jsonPath("$.message").value("Định dạng số điện thoại không hợp lệ"));

            verify(authService, never()).forgotPassword(any(ForgotPasswordRequest.class));
        }

        @Test
        @DisplayName("[Alternate Path] Rate limit exceeded — returns too-many-requests response")
        void forgotPassword_rateLimitExceeded_returnsTooManyRequests() throws Exception {
            doThrow(new AppException(ErrorCode.PASSWORD_RESET_RATE_LIMIT_EXCEEDED))
                    .when(authService).forgotPassword(new ForgotPasswordRequest(PHONE));

            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"phone_number":"0912345678"}
                                    """))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.code").value("3022"));
        }

        @Test
        @DisplayName("[Exception Path] Service throws unexpected exception — returns standard server error")
        void forgotPassword_serviceThrows_returnsStandardServerError() throws Exception {
            doThrow(new IllegalStateException("service unavailable"))
                    .when(authService).forgotPassword(new ForgotPasswordRequest(PHONE));

            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"phone_number":"0912345678"}
                                    """))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("POST /api/v1/auth/reset-password")
    class ResetPasswordTests {

        @Test
        @DisplayName("[Happy Path] Valid reset payload — returns reset confirmation")
        void resetPassword_validPayload_returnsResetConfirmation() throws Exception {
            mockMvc.perform(post(BASE_URL + "/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone_number":"0912345678",
                                      "reset_token":"123456",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Đặt lại mật khẩu thành công"))
                    .andExpect(jsonPath("$.data").isMap())
                    .andExpect(jsonPath("$.data").isEmpty());

            verify(authService).resetPassword(new ResetPasswordRequest(
                    PHONE, "123456", "NewPassword123!", "NewPassword123!"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing reset token — returns required parameter error")
        void resetPassword_missingToken_returnsRequiredParameterError() throws Exception {
            mockMvc.perform(post(BASE_URL + "/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone_number":"0912345678",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc"));

            verify(authService, never()).resetPassword(any(ResetPasswordRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid or expired reset token — returns unauthorized response")
        void resetPassword_invalidToken_returnsUnauthorized() throws Exception {
            doThrow(new AppException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID))
                    .when(authService).resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "NewPassword123!", "NewPassword123!"));

            mockMvc.perform(post(BASE_URL + "/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone_number":"0912345678",
                                      "reset_token":"123456",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3021"));
        }

        @Test
        @DisplayName("[Exception Path] Service throws unexpected exception — returns standard server error")
        void resetPassword_serviceThrows_returnsStandardServerError() throws Exception {
            doThrow(new IllegalStateException("service unavailable"))
                    .when(authService).resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "NewPassword123!", "NewPassword123!"));

            mockMvc.perform(post(BASE_URL + "/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone_number":"0912345678",
                                      "reset_token":"123456",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("PUT /api/v1/auth/change-password")
    class ChangePasswordTests {

        @Test
        @DisplayName("[Happy Path] Authorization header and payload — forwards header and returns success")
        void changePassword_authorizationHeaderAndPayload_forwardsHeaderAndReturnsSuccess() throws Exception {
            mockMvc.perform(put(BASE_URL + "/change-password")
                            .header("Authorization", BEARER_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "current_password":"OldPassword123!",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Đổi mật khẩu thành công"))
                    .andExpect(jsonPath("$.data").doesNotExist());

            verify(authService).changePassword(
                    BEARER_TOKEN,
                    new ChangePasswordRequest(
                            "OldPassword123!", "NewPassword123!", "NewPassword123!"));
        }

        @Test
        @DisplayName("[Unhappy Path] Blank required field — returns validation error without service call")
        void changePassword_blankRequiredField_returnsValidationErrorWithoutServiceCall() throws Exception {
            mockMvc.perform(put(BASE_URL + "/change-password")
                            .header("Authorization", BEARER_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "current_password":"",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc"));

            verify(authService, never()).changePassword(
                    anyString(), any(ChangePasswordRequest.class));
        }

        @Test
        @DisplayName("[Exception Path] Service throws unexpected exception — returns standard server error")
        void changePassword_serviceThrows_returnsStandardServerError() throws Exception {
            doThrow(new IllegalStateException("service unavailable"))
                    .when(authService).changePassword(
                            BEARER_TOKEN,
                            new ChangePasswordRequest(
                                    "OldPassword123!", "NewPassword123!", "NewPassword123!"));

            mockMvc.perform(put(BASE_URL + "/change-password")
                            .header("Authorization", BEARER_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "current_password":"OldPassword123!",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

}
