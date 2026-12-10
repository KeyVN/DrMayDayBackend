package com.example.drmayday.features.notification.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.notification.dto.CreateNotificationRequest;
import com.example.drmayday.features.notification.dto.NotificationItemResponse;
import com.example.drmayday.features.notification.dto.NotificationPageResponse;
import com.example.drmayday.features.notification.service.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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

import java.time.OffsetDateTime;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = NotificationControllerTest.TestWebConfiguration.class)
class NotificationControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({NotificationController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain notificationTestSecurityFilterChain(HttpSecurity http) throws Exception {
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

    private static UserPrincipal adminUser() {
        return UserPrincipal.create(1L, 1L, "0900000001", "admin");
    }

    @Nested
    @DisplayName("NOTIF01_GET_NOTIFICATIONS")
    class GetNotificationsTests {

        @Test
        @DisplayName("[Happy Path] GET /api/v1/notifications returns Slide paginated items matching Zod NotificationItem")
        void getNotifications_defaultsAndExplicitParams_returns200() throws Exception {
            OffsetDateTime ts1 = OffsetDateTime.parse("2026-12-01T07:00:00Z");
            OffsetDateTime ts2 = OffsetDateTime.parse("2026-12-01T06:00:00Z");

            NotificationPageResponse pageResponse = NotificationPageResponse.builder()
                    .items(List.of(
                            NotificationItemResponse.builder()
                                    .id("105")
                                    .title("Đã có kết quả xét nghiệm mới")
                                    .body("Xét nghiệm IgE toàn phần đã có kết quả: 180 IU/mL")
                                    .type("lab_result")
                                    .referenceId("patient_lab:101")
                                    .isRead(false)
                                    .createdAt(ts1)
                                    .build(),
                            NotificationItemResponse.builder()
                                    .id("104")
                                    .title("Thông báo chung")
                                    .body("Cập nhật lịch làm việc phòng khám")
                                    .type("general")
                                    .referenceId(null)
                                    .isRead(true)
                                    .createdAt(ts2)
                                    .build()
                    ))
                    .page(1)
                    .limit(20)
                    .totalRecords(2L)
                    .totalPages(1)
                    .build();

            when(notificationService.getNotifications(1, 20)).thenReturn(pageResponse);

            mockMvc.perform(get("/api/v1/notifications").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.page").value(1))
                    .andExpect(jsonPath("$.data.limit").value(20))
                    .andExpect(jsonPath("$.data.total_records").value(2))
                    .andExpect(jsonPath("$.data.total_pages").value(1))
                    .andExpect(jsonPath("$.data.items.length()").value(2))
                    .andExpect(jsonPath("$.data.items[0].id").value("105"))
                    .andExpect(jsonPath("$.data.items[0].title").value("Đã có kết quả xét nghiệm mới"))
                    .andExpect(jsonPath("$.data.items[0].body").value("Xét nghiệm IgE toàn phần đã có kết quả: 180 IU/mL"))
                    .andExpect(jsonPath("$.data.items[0].type").value("lab_result"))
                    .andExpect(jsonPath("$.data.items[0].reference_id").value("patient_lab:101"))
                    .andExpect(jsonPath("$.data.items[0].is_read").value(false))
                    .andExpect(jsonPath("$.data.items[0].isRead").doesNotExist())
                    .andExpect(jsonPath("$.data.items[0].created_at").value("2026-12-01T07:00:00Z"))
                    .andExpect(jsonPath("$.data.items[1].reference_id").value(nullValue()))
                    .andExpect(jsonPath("$.data.items[1].is_read").value(true));

            verify(notificationService).getNotifications(1, 20);
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid pagination returns 400 code 2003")
        void getNotifications_invalidPagination_returns400Code2003() throws Exception {
            when(notificationService.getNotifications(0, 20))
                    .thenThrow(new AppException(ErrorCode.INVALID_PARAMETER_VALUE));

            mockMvc.perform(get("/api/v1/notifications")
                            .param("page", "0")
                            .param("limit", "20")
                            .with(user(doctorUser())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Compat & Security] Supports ?size= fallback and rejects unauthenticated requests")
        void getNotifications_sizeFallbackAndUnauthenticated() throws Exception {
            when(notificationService.getNotifications(2, 5))
                    .thenReturn(NotificationPageResponse.builder()
                            .items(List.of())
                            .page(2)
                            .limit(5)
                            .totalRecords(0L)
                            .totalPages(0)
                            .build());

            mockMvc.perform(get("/api/v1/notifications")
                            .param("page", "2")
                            .param("size", "5")
                            .with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.page").value(2))
                    .andExpect(jsonPath("$.data.limit").value(5));

            mockMvc.perform(get("/api/v1/notifications"))
                    .andExpect(status().is4xxClientError());
            mockMvc.perform(put("/api/v1/notifications/105/read"))
                    .andExpect(status().is4xxClientError());
            mockMvc.perform(delete("/api/v1/notifications/105"))
                    .andExpect(status().is4xxClientError());
        }
    }

    @Nested
    @DisplayName("NOTIF02_PUT_MARK_AS_READ")
    class MarkAsReadTests {

        @Test
        @DisplayName("[Happy Path] PUT /api/v1/notifications/{id}/read returns updated NotificationItem with is_read=true")
        void markAsRead_owner_returns200() throws Exception {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T07:00:00Z");
            when(notificationService.markAsRead("105")).thenReturn(
                    NotificationItemResponse.builder()
                            .id("105")
                            .title("Đã có kết quả xét nghiệm mới")
                            .body("Xét nghiệm CRP đã có kết quả: 4.2 mg/L")
                            .type("lab_result")
                            .referenceId("patient_lab:101")
                            .isRead(true)
                            .createdAt(ts)
                            .build()
            );

            mockMvc.perform(put("/api/v1/notifications/105/read").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.id").value("105"))
                    .andExpect(jsonPath("$.data.type").value("lab_result"))
                    .andExpect(jsonPath("$.data.reference_id").value("patient_lab:101"))
                    .andExpect(jsonPath("$.data.is_read").value(true))
                    .andExpect(jsonPath("$.data.created_at").value("2026-12-01T07:00:00Z"));
        }

        @Test
        @DisplayName("[Security & Unhappy Path] Missing notification returns 404 (9994) and non-owner returns 403 (1009)")
        void markAsRead_notFoundOrForbidden() throws Exception {
            when(notificationService.markAsRead("999"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));

            mockMvc.perform(put("/api/v1/notifications/999/read").with(user(patientUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));

            when(notificationService.markAsRead("105"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN));

            mockMvc.perform(put("/api/v1/notifications/105/read").with(user(doctorUser())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }
    }

    @Nested
    @DisplayName("NOTIF04_DELETE_NOTIFICATION")
    class DeleteNotificationTests {

        @Test
        @DisplayName("[Happy Path] DELETE /api/v1/notifications/{id} returns 200 OK BaseResponse.ok()")
        void deleteNotification_owner_returns200() throws Exception {
            doNothing().when(notificationService).deleteNotification("105");

            mockMvc.perform(delete("/api/v1/notifications/105").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Thành công"));

            verify(notificationService).deleteNotification("105");
        }

        @Test
        @DisplayName("[Security & Unhappy Path] Missing notification returns 404 (9994) and non-owner returns 403 (1009)")
        void deleteNotification_notFoundOrForbidden() throws Exception {
            doThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND))
                    .when(notificationService).deleteNotification("999");

            mockMvc.perform(delete("/api/v1/notifications/999").with(user(patientUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));

            doThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN))
                    .when(notificationService).deleteNotification("105");

            mockMvc.perform(delete("/api/v1/notifications/105").with(user(doctorUser())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }
    }

    @Nested
    @DisplayName("SLIDE10_POST_CREATE_NOTIFICATION")
    class CreateNotificationTests {

        @Test
        @DisplayName("[Happy Path] POST /api/v1/notifications returns 201 (1001) for ADMIN and DOCTOR/BAC_SI")
        void createNotification_adminAndDoctor_returns201() throws Exception {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-10T08:00:00Z");
            when(notificationService.createNotification(any(CreateNotificationRequest.class)))
                    .thenReturn(NotificationItemResponse.builder()
                            .id("301")
                            .title("Nhắc lịch tái khám")
                            .body("Bạn có lịch tái khám ngày mai")
                            .type("appointment")
                            .referenceId("101")
                            .isRead(false)
                            .createdAt(ts)
                            .build());

            mockMvc.perform(post("/api/v1/notifications")
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "account_id": 50,
                                      "title": "Nhắc lịch tái khám",
                                      "body": "Bạn có lịch tái khám ngày mai",
                                      "type": "appointment",
                                      "reference_id": "101"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("301"))
                    .andExpect(jsonPath("$.data.type").value("appointment"))
                    .andExpect(jsonPath("$.data.reference_id").value("101"))
                    .andExpect(jsonPath("$.data.is_read").value(false));

            mockMvc.perform(post("/api/v1/notifications")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "person_id": 9,
                                      "title": "Nhắc lịch tái khám",
                                      "body": "Bạn có lịch tái khám ngày mai",
                                      "type": "appointment",
                                      "reference_id": "101"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));
        }

        @Test
        @DisplayName("[Security] Patient role receives 403 (1009) and unauthenticated receives 4xx")
        void createNotification_patientOrUnauthenticated_rejected() throws Exception {
            String payload = """
                    {
                      "account_id": 50,
                      "title": "Test",
                      "body": "Body",
                      "type": "general"
                    }
                    """;

            mockMvc.perform(post("/api/v1/notifications")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            mockMvc.perform(post("/api/v1/notifications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().is4xxClientError());

            verifyNoInteractions(notificationService);
        }

        @Test
        @DisplayName("[Validation & NotFound] Rejects missing fields (2001), invalid type (2003), missing recipient (9994)")
        void createNotification_validationAndNotFound_returnsExpectedCodes() throws Exception {
            mockMvc.perform(post("/api/v1/notifications")
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "account_id": 50,
                                      "title": " ",
                                      "body": "Body",
                                      "type": "general"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            mockMvc.perform(post("/api/v1/notifications")
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "account_id": 50,
                                      "title": "Title",
                                      "body": "Body",
                                      "type": "invalid_type"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));

            verifyNoInteractions(notificationService);

            when(notificationService.createNotification(any(CreateNotificationRequest.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));

            mockMvc.perform(post("/api/v1/notifications")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "account_id": 9999,
                                      "title": "Title",
                                      "body": "Body",
                                      "type": "general"
                                    }
                                    """))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }
    }
}
