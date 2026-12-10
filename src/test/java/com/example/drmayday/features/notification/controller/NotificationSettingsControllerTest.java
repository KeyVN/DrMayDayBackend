package com.example.drmayday.features.notification.controller;

import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.notification.dto.NotificationSettingsRequest;
import com.example.drmayday.features.notification.dto.NotificationSettingsResponse;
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
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = NotificationSettingsControllerTest.TestWebConfiguration.class)
class NotificationSettingsControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({NotificationSettingsController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain settingsTestSecurityFilterChain(HttpSecurity http) throws Exception {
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

    @Test
    @DisplayName("[Happy Path] GET /api/v1/notification-settings returns snake_case defaults")
    void getNotificationSettings_authenticated_returns200() throws Exception {
        when(notificationService.getNotificationSettings()).thenReturn(
                NotificationSettingsResponse.builder()
                        .appointmentReminderEnabled(true)
                        .labResultEnabled(true)
                        .uas7ReminderEnabled(true)
                        .soundEnabled(true)
                        .build()
        );

        mockMvc.perform(get("/api/v1/notification-settings").with(user(patientUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.appointment_reminder_enabled").value(true))
                .andExpect(jsonPath("$.data.lab_result_enabled").value(true))
                .andExpect(jsonPath("$.data.uas7_reminder_enabled").value(true))
                .andExpect(jsonPath("$.data.sound_enabled").value(true))
                .andExpect(jsonPath("$.data.appointmentReminderEnabled").doesNotExist());

        verify(notificationService).getNotificationSettings();
    }

    @Test
    @DisplayName("[Happy Path] PUT /api/v1/notification-settings updates and returns snake_case response")
    void updateNotificationSettings_authenticated_returns200() throws Exception {
        when(notificationService.updateNotificationSettings(any(NotificationSettingsRequest.class))).thenReturn(
                NotificationSettingsResponse.builder()
                        .appointmentReminderEnabled(true)
                        .labResultEnabled(false)
                        .uas7ReminderEnabled(false)
                        .soundEnabled(true)
                        .build()
        );

        mockMvc.perform(put("/api/v1/notification-settings")
                        .with(user(patientUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "appointment_reminder_enabled": true,
                                  "lab_result_enabled": false,
                                  "uas7_reminder_enabled": false,
                                  "sound_enabled": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.appointment_reminder_enabled").value(true))
                .andExpect(jsonPath("$.data.lab_result_enabled").value(false))
                .andExpect(jsonPath("$.data.uas7_reminder_enabled").value(false))
                .andExpect(jsonPath("$.data.sound_enabled").value(true));

        verify(notificationService).updateNotificationSettings(any(NotificationSettingsRequest.class));
    }

    @Test
    @DisplayName("[Security] Unauthenticated GET and PUT /api/v1/notification-settings return 4xx")
    void notificationSettings_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(get("/api/v1/notification-settings"))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(put("/api/v1/notification-settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sound_enabled\": false}"))
                .andExpect(status().is4xxClientError());
    }
}
