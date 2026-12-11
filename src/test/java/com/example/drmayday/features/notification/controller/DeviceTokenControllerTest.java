package com.example.drmayday.features.notification.controller;

import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.notification.dto.DeviceTokenRequest;
import com.example.drmayday.features.notification.dto.DeviceTokenResponse;
import com.example.drmayday.features.notification.service.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = DeviceTokenControllerTest.TestWebConfiguration.class)
class DeviceTokenControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({DeviceTokenController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain deviceTokenTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(50L, 9L, "0912345678", "benh_nhan");
    }

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(30L, 12L, "0900000002", "bac_si");
    }

    @Test
    @DisplayName("[Happy Path] POST /api/v1/device-tokens returns 200 (1000) with fcm_token and device_type for patient & doctor")
    void registerDeviceToken_authenticatedUsers_returns200() throws Exception {
        when(notificationService.registerDeviceToken(any(DeviceTokenRequest.class)))
                .thenReturn(DeviceTokenResponse.builder()
                        .fcmToken("tok_abc_123")
                        .deviceType("android")
                        .build());

        mockMvc.perform(post("/api/v1/device-tokens")
                        .with(user(patientUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fcm_token": "tok_abc_123",
                                  "device_type": "android"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.fcm_token").value("tok_abc_123"))
                .andExpect(jsonPath("$.data.device_type").value("android"));

        when(notificationService.registerDeviceToken(any(DeviceTokenRequest.class)))
                .thenReturn(DeviceTokenResponse.builder()
                        .fcmToken("tok_ios_456")
                        .deviceType("ios")
                        .build());

        mockMvc.perform(post("/api/v1/device-tokens")
                        .with(user(doctorUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fcm_token": "tok_ios_456",
                                  "device_type": "ios"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.fcm_token").value("tok_ios_456"))
                .andExpect(jsonPath("$.data.device_type").value("ios"));

        verify(notificationService, org.mockito.Mockito.times(2)).registerDeviceToken(any(DeviceTokenRequest.class));
    }

    @Test
    @DisplayName("[Validation] POST /api/v1/device-tokens rejects blank fields with 2001 and invalid device_type with 2003")
    void registerDeviceToken_validationErrors_returns2001Or2003() throws Exception {
        mockMvc.perform(post("/api/v1/device-tokens")
                        .with(user(patientUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fcm_token": "   ",
                                  "device_type": "android"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2001"));

        mockMvc.perform(post("/api/v1/device-tokens")
                        .with(user(patientUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fcm_token": "tok_abc",
                                  "device_type": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2001"));

        mockMvc.perform(post("/api/v1/device-tokens")
                        .with(user(patientUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fcm_token": "tok_abc",
                                  "device_type": "web"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2003"));

        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("[Trim Tolerance] POST /api/v1/device-tokens accepts 512-char fcm_token padded with whitespace")
    void registerDeviceToken_padded512CharToken_passesDtoValidation() throws Exception {
        String maxToken = "x".repeat(512);
        when(notificationService.registerDeviceToken(any(DeviceTokenRequest.class)))
                .thenReturn(DeviceTokenResponse.builder()
                        .fcmToken(maxToken)
                        .deviceType("android")
                        .build());

        mockMvc.perform(post("/api/v1/device-tokens")
                        .with(user(patientUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fcm_token": "  %s  ",
                                  "device_type": "android"
                                }
                                """.formatted(maxToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.fcm_token").value(maxToken));
    }

    @Test
    @DisplayName("[Security] POST /api/v1/device-tokens rejects unauthenticated caller")
    void registerDeviceToken_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(post("/api/v1/device-tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fcm_token": "tok_abc",
                                  "device_type": "android"
                                }
                                """))
                .andExpect(status().is4xxClientError());

        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("[Happy Path] DELETE /api/v1/device-tokens unregisters token for authenticated user")
    void unregisterDeviceToken_authenticated_returns200() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/device-tokens")
                        .param("fcm_token", "tok_abc")
                        .with(user(patientUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"));

        org.mockito.Mockito.verify(notificationService).unregisterDeviceToken("tok_abc");
    }

    @Test
    @DisplayName("[Security] DELETE /api/v1/device-tokens rejects unauthenticated caller")
    void unregisterDeviceToken_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/device-tokens")
                        .param("fcm_token", "tok_abc"))
                .andExpect(status().is4xxClientError());

        verifyNoInteractions(notificationService);
    }
}
