package com.example.drmayday.features.auth.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordResponse;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.RefreshTokenRequest;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.dto.SignupRequest;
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
    @DisplayName("AUTH_SIGNUP")
    class SignupTests {

        private static final String SIGNUP_PHONE = "0987654321";

        @Test
        @DisplayName("[Happy Path] Valid patient signup payload — returns 201 Created with token and user info")
        void signup_validRequest_returnsCreatedTokenResponse() throws Exception {
            SignupRequest expectedRequest = new SignupRequest(
                    SIGNUP_PHONE, "optional@mail.com", "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT");
            when(authService.signup(expectedRequest))
                    .thenReturn(new LoginResponse(
                            "signed-token",
                            "Bearer",
                            3600,
                            new LoginResponse.UserInfo(
                                    10L, 10L, SIGNUP_PHONE, "Nguyễn Văn B", SIGNUP_PHONE, 4L, "benh_nhan", true)
                    ));

            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "email":"optional@mail.com",
                                      "password":"Password@123",
                                      "confirm_password":"Password@123",
                                      "full_name":"Nguyễn Văn B",
                                      "role":"PATIENT"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.message").value("Tạo thành công"))
                    .andExpect(jsonPath("$.data.access_token").value("signed-token"))
                    .andExpect(jsonPath("$.data.token_type").value("Bearer"))
                    .andExpect(jsonPath("$.data.expires_in").value(3600))
                    .andExpect(jsonPath("$.data.user.user_id").value(10))
                    .andExpect(jsonPath("$.data.user.person_id").value(10))
                    .andExpect(jsonPath("$.data.user.username").value(SIGNUP_PHONE))
                    .andExpect(jsonPath("$.data.user.full_name").value("Nguyễn Văn B"))
                    .andExpect(jsonPath("$.data.user.phone_number").value(SIGNUP_PHONE))
                    .andExpect(jsonPath("$.data.user.role_id").value(4))
                    .andExpect(jsonPath("$.data.user.role_name").value("benh_nhan"))
                    .andExpect(jsonPath("$.data.user.is_active").value(true));

            verify(authService).signup(expectedRequest);
        }

        @Test
        @DisplayName("[Alternate Path] Minimal payload without email, confirm_password, or role — returns 201 Created")
        void signup_minimalPayload_returnsCreated() throws Exception {
            SignupRequest expectedRequest = new SignupRequest(
                    SIGNUP_PHONE, null, "Password@123", null, "Nguyễn Văn B", null);
            when(authService.signup(expectedRequest))
                    .thenReturn(new LoginResponse(
                            "signed-token",
                            "Bearer",
                            3600,
                            new LoginResponse.UserInfo(
                                    10L, 10L, SIGNUP_PHONE, "Nguyễn Văn B", SIGNUP_PHONE, 4L, "benh_nhan", true)
                    ));

            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "password":"Password@123",
                                      "full_name":"Nguyễn Văn B"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.access_token").value("signed-token"));

            verify(authService).signup(expectedRequest);
        }

        @Test
        @DisplayName("[Unhappy Path] Blank phone — returns 400 with code 2001 without service call")
        void signup_blankPhone_returnsMissingParameterError() throws Exception {
            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"",
                                      "password":"Password@123",
                                      "full_name":"Nguyễn Văn B"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc"))
                    .andExpect(jsonPath("$.data").doesNotExist());

            verify(authService, never()).signup(any(SignupRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing full_name — returns 400 with code 2001 without service call")
        void signup_missingFullName_returnsMissingParameterError() throws Exception {
            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "password":"Password@123"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc"));

            verify(authService, never()).signup(any(SignupRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid phone format — returns 400 with code 2004 without service call")
        void signup_invalidPhoneFormat_returnsPhoneFormatError() throws Exception {
            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"not-a-phone",
                                      "password":"Password@123",
                                      "full_name":"Nguyễn Văn B"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2004"))
                    .andExpect(jsonPath("$.message").value("Định dạng số điện thoại không hợp lệ"));

            verify(authService, never()).signup(any(SignupRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Full name over 150 chars — returns 400 with code 2003 without service call")
        void signup_fullNameTooLong_returnsInvalidParameterValue() throws Exception {
            String longName = "A".repeat(151);
            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "password":"Password@123",
                                      "full_name":"%s"
                                    }
                                    """.formatted(longName)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"))
                    .andExpect(jsonPath("$.message").value("Giá trị tham số không hợp lệ"));

            verify(authService, never()).signup(any(SignupRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Mismatched confirm_password — returns 400 with code 2003")
        void signup_mismatchedConfirmPassword_returnsInvalidParameterValue() throws Exception {
            when(authService.signup(any(SignupRequest.class)))
                    .thenThrow(new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mật khẩu và mật khẩu xác nhận không khớp"));

            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "password":"Password@123",
                                      "confirm_password":"Different@123",
                                      "full_name":"Nguyễn Văn B"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate phone conflict — returns 409 with code 1010")
        void signup_duplicatePhone_returnsSlideConflict() throws Exception {
            when(authService.signup(any(SignupRequest.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_CONFLICT, "Số điện thoại đã được đăng ký tài khoản"));

            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "password":"Password@123",
                                      "confirm_password":"Password@123",
                                      "full_name":"Nguyễn Văn B"
                                    }
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));
        }

        @Test
        @DisplayName("[Unhappy Path] Disallowed role DOCTOR — returns 403 with code 1009")
        void signup_disallowedRole_returnsSlideForbidden() throws Exception {
            when(authService.signup(any(SignupRequest.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN, "Chỉ cho phép đăng ký tài khoản bệnh nhân"));

            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "password":"Password@123",
                                      "confirm_password":"Password@123",
                                      "full_name":"BS Test",
                                      "role":"DOCTOR"
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        @Test
        @DisplayName("[Exception Path] Service throws unexpected exception — returns 500 with code 9999")
        void signup_serviceThrows_returnsStandardServerError() throws Exception {
            when(authService.signup(any(SignupRequest.class)))
                    .thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(post(BASE_URL + "/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0987654321",
                                      "password":"Password@123",
                                      "confirm_password":"Password@123",
                                      "full_name":"Nguyễn Văn B"
                                    }
                                    """))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"))
                    .andExpect(jsonPath("$.message").value("Lỗi hệ thống nội bộ"))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }
    }

    @Nested
    @DisplayName("AUTH_LOGIN")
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
        @DisplayName("[Alternate Path] Phone alias — accepts {\"phone\":...} for login")
        void login_phoneAlias_acceptsRequest() throws Exception {
            when(authService.login(new LoginRequest(PHONE, "Password123!")))
                    .thenReturn(new LoginResponse("signed-token", "Bearer", 3600, null));

            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"phone":"0912345678","password":"Password123!"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.access_token").value("signed-token"));

            verify(authService).login(new LoginRequest(PHONE, "Password123!"));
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
    @DisplayName("AUTH_LOGOUT")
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
    @DisplayName("AUTH_FORGOT_PASSWORD")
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
        @DisplayName("[Alternate Path] Phone alias — accepts {\"phone\":...} for forgot-password")
        void forgotPassword_phoneAlias_returnsRecoveryConfirmation() throws Exception {
            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"phone":"0912345678"}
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
    @DisplayName("AUTH_RESET_PASSWORD")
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
        @DisplayName("[Alternate Path] Phone alias — accepts {\"phone\":...} for reset-password")
        void resetPassword_phoneAlias_returnsResetConfirmation() throws Exception {
            mockMvc.perform(post(BASE_URL + "/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phone":"0912345678",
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
    @DisplayName("AUTH_CHANGE_PASSWORD")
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

    @Nested
    @DisplayName("AUTH_REFRESH_EMAIL_AND_OTP_FALLBACK")
    class RefreshEmailAndOtpFallbackTests {

        @Test
        @DisplayName("[Happy Path] POST /refresh — rotates token and returns new access + refresh tokens and email")
        void refresh_validToken_returnsRotatedTokens() throws Exception {
            when(authService.refreshToken(new RefreshTokenRequest("refresh-old")))
                    .thenReturn(new LoginResponse(
                            "access-new",
                            "refresh-new",
                            "Bearer",
                            3600,
                            604800L,
                            new LoginResponse.UserInfo(
                                    42L, 9L, "test-user", "Test User", PHONE, "user@mail.com", 7L, "admin", true)
                    ));

            mockMvc.perform(post(BASE_URL + "/refresh")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"refresh_token":"refresh-old"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.access_token").value("access-new"))
                    .andExpect(jsonPath("$.data.refresh_token").value("refresh-new"))
                    .andExpect(jsonPath("$.data.refresh_expires_in").value(604800))
                    .andExpect(jsonPath("$.data.user.email").value("user@mail.com"));

            verify(authService).refreshToken(new RefreshTokenRequest("refresh-old"));
        }

        @Test
        @DisplayName("[Unhappy Path] POST /refresh — blank refresh_token returns 400 / 2001")
        void refresh_blankToken_returnsValidationError() throws Exception {
            mockMvc.perform(post(BASE_URL + "/refresh")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"refresh_token":"   "}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            verify(authService, never()).refreshToken(any(RefreshTokenRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] POST /refresh — revoked or access token returns 401 / 3001")
        void refresh_invalidToken_returnsUnauthorized() throws Exception {
            when(authService.refreshToken(new RefreshTokenRequest("bad-token")))
                    .thenThrow(new AppException(ErrorCode.TOKEN_INVALID));

            mockMvc.perform(post(BASE_URL + "/refresh")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"refresh_token":"bad-token"}
                                    """))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3001"));
        }

        @Test
        @DisplayName("[Happy Path] POST /logout — forwards optional refresh_token body")
        void logout_withRefreshToken_forwardsBothTokens() throws Exception {
            mockMvc.perform(post(BASE_URL + "/logout")
                            .header("Authorization", BEARER_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"refresh_token":"refresh-123"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            verify(authService).logout(BEARER_TOKEN, "refresh-123");
        }

        @Test
        @DisplayName("[Happy Path] POST /login — email alias works and serializes refresh_token + email")
        void login_emailAlias_returnsTokensAndEmail() throws Exception {
            when(authService.login(new LoginRequest("user@mail.com", "Password123!")))
                    .thenReturn(new LoginResponse(
                            "access-1",
                            "refresh-1",
                            "Bearer",
                            3600,
                            604800L,
                            new LoginResponse.UserInfo(
                                    42L, 9L, "test-user", "Test User", PHONE, "user@mail.com", 7L, "admin", true)
                    ));

            mockMvc.perform(post(BASE_URL + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"user@mail.com","password":"Password123!"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.access_token").value("access-1"))
                    .andExpect(jsonPath("$.data.refresh_token").value("refresh-1"))
                    .andExpect(jsonPath("$.data.user.email").value("user@mail.com"));
        }

        @Test
        @DisplayName("[Happy Path] POST /forgot-password — accepts email and returns dev_otp when present")
        void forgotPassword_emailWithDevOtp_returnsDevOtp() throws Exception {
            when(authService.forgotPassword(new ForgotPasswordRequest(null, "user@mail.com")))
                    .thenReturn(new ForgotPasswordResponse("654321"));

            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"user@mail.com"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.dev_otp").value("654321"));
        }

        @Test
        @DisplayName("[Unhappy Path] POST /forgot-password — missing both phone and email returns 400 / 2001")
        void forgotPassword_missingIdentifiers_returns2001() throws Exception {
            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            verify(authService, never()).forgotPassword(any(ForgotPasswordRequest.class));
        }

        @Test
        @DisplayName("[Unhappy Path] POST /forgot-password — invalid email returns 400 / 2003")
        void forgotPassword_invalidEmail_returns2003() throws Exception {
            mockMvc.perform(post(BASE_URL + "/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"invalid-email"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));

            verify(authService, never()).forgotPassword(any(ForgotPasswordRequest.class));
        }

        @Test
        @DisplayName("[Happy Path] POST /reset-password — accepts email identifier")
        void resetPassword_emailIdentifier_returnsSuccess() throws Exception {
            mockMvc.perform(post(BASE_URL + "/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "email":"user@mail.com",
                                      "reset_token":"123456",
                                      "new_password":"NewPassword123!",
                                      "confirm_password":"NewPassword123!"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            verify(authService).resetPassword(new ResetPasswordRequest(
                    null, "user@mail.com", "123456", "NewPassword123!", "NewPassword123!"));
        }
    }

}
