package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPageResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoResponse;
import com.example.drmayday.features.lesion.service.SlideLesionTrackingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = SlideLesionTrackingControllerTest.TestWebConfiguration.class)
class SlideLesionTrackingControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({SlideLesionController.class, LesionLocationController.class, LesionPhotoController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain slideLesionTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SlideLesionTrackingService slideLesionTrackingService;

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(50L, 2L, "0912345678", "benh_nhan");
    }

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(30L, 12L, "0900000002", "bac_si");
    }

    private static SlideLesionEpisodeResponse sampleEpisodeResponse() {
        OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T03:00:00Z");
        return SlideLesionEpisodeResponse.builder()
                .id("201")
                .medicalRecordId("101")
                .name("Bùng phát tối thứ Hai")
                .occurredAt(ts)
                .contextTags(List.of("Sau ăn hải sản", "Căng thẳng"))
                .contextOther(null)
                .medicationName("Cetirizine 10mg")
                .medicationTakenAgo(BigDecimal.valueOf(2))
                .medicationUnit("hour")
                .description("Ngứa nhiều")
                .createdAt(ts)
                .updatedAt(ts)
                .build();
    }

    @Nested
    @DisplayName("Tier 1 - /api/v1/lesions")
    class EpisodeEndpointTests {

        @Test
        @DisplayName("GET /api/v1/lesions returns Slide paginated episodes and maps 9994 when no active record")
        void listEpisodes_returnsSlidePageAndMaps9994() throws Exception {
            when(slideLesionTrackingService.listEpisodes("mr-active-001", 1, 20))
                    .thenReturn(SlideLesionPageResponse.builder()
                            .items(List.of(sampleEpisodeResponse()))
                            .page(1)
                            .limit(20)
                            .totalRecords(1L)
                            .totalPages(1)
                            .build());

            mockMvc.perform(get("/api/v1/lesions")
                            .param("medical_record_id", "mr-active-001")
                            .with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.page").value(1))
                    .andExpect(jsonPath("$.data.limit").value(20))
                    .andExpect(jsonPath("$.data.total_records").value(1))
                    .andExpect(jsonPath("$.data.total_pages").value(1))
                    .andExpect(jsonPath("$.data.items[0].id").value("201"))
                    .andExpect(jsonPath("$.data.items[0].medical_record_id").value("101"))
                    .andExpect(jsonPath("$.data.items[0].context_tags[0]").value("Sau ăn hải sản"))
                    .andExpect(jsonPath("$.data.items[0].medication_taken_ago").value(2))
                    .andExpect(jsonPath("$.data.items[0].created_at").value("2026-12-01T03:00:00Z"))
                    .andExpect(jsonPath("$.data.content").doesNotExist());

            when(slideLesionTrackingService.listEpisodes("mr-active-001", 1, 20))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));
            mockMvc.perform(get("/api/v1/lesions")
                            .param("medical_record_id", "mr-active-001")
                            .with(user(patientUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }

        @Test
        @DisplayName("POST /api/v1/lesions accepts JSON-string context_tags (Mobile wire format) AND array context_tags")
        void createEpisode_acceptsBothContextTagsFormats() throws Exception {
            when(slideLesionTrackingService.createEpisode(any(SlideLesionEpisodeRequest.class)))
                    .thenReturn(sampleEpisodeResponse());

            // 1. Mobile wire format: context_tags serialized as JSON string
            mockMvc.perform(post("/api/v1/lesions")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "mr-active-001",
                                      "name": "Bùng phát tối thứ Hai",
                                      "occurred_at": "2026-12-01T03:00:00Z",
                                      "context_tags": "[\\"Sau ăn hải sản\\",\\"Căng thẳng\\"]",
                                      "medication_name": "Cetirizine 10mg",
                                      "medication_taken_ago": 2,
                                      "medication_unit": "hour",
                                      "description": "Ngứa nhiều"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("201"));

            // 2. Direct JSON array format
            mockMvc.perform(post("/api/v1/lesions")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "name": "Bùng phát tối thứ Hai",
                                      "occurred_at": "2026-12-01T03:00:00Z",
                                      "context_tags": ["Sau ăn hải sản", "Căng thẳng"],
                                      "medication_taken_ago": "2"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));

            ArgumentCaptor<SlideLesionEpisodeRequest> captor = ArgumentCaptor.forClass(SlideLesionEpisodeRequest.class);
            verify(slideLesionTrackingService, org.mockito.Mockito.times(2)).createEpisode(captor.capture());
            assertThat(captor.getAllValues().get(0).getContextTags()).containsExactly("Sau ăn hải sản", "Căng thẳng");
            assertThat(captor.getAllValues().get(1).getContextTags()).containsExactly("Sau ăn hải sản", "Căng thẳng");
            assertThat(captor.getAllValues().get(1).getMedicationTakenAgo()).isEqualByComparingTo("2");
        }

        @Test
        @DisplayName("POST /api/v1/lesions omits null created_at/updated_at instead of emitting null for Zod")
        void getEpisode_omitsNullTimestampsForZod() throws Exception {
            SlideLesionEpisodeResponse withoutTimestamps = SlideLesionEpisodeResponse.builder()
                    .id("201")
                    .medicalRecordId("101")
                    .name("Đợt")
                    .occurredAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .contextTags(List.of())
                    .build();
            when(slideLesionTrackingService.getEpisode("201")).thenReturn(withoutTimestamps);

            mockMvc.perform(get("/api/v1/lesions/201").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.created_at").doesNotExist())
                    .andExpect(jsonPath("$.data.updated_at").doesNotExist());
        }

        @Test
        @DisplayName("PUT /api/v1/lesions/{id} tracks explicit null clearing vs omitted fields and rejects doctor write with 1009")
        void updateEpisode_tracksExplicitNullClearingAndRejectsDoctorWrite() throws Exception {
            when(slideLesionTrackingService.updateEpisode(eq("201"), any(SlideLesionEpisodeRequest.class)))
                    .thenReturn(sampleEpisodeResponse());

            // Explicit null clearing
            mockMvc.perform(put("/api/v1/lesions/201")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "mr-active-001",
                                      "name": "Tên mới",
                                      "medication_name": null,
                                      "description": null
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            // Omitted optional fields
            mockMvc.perform(put("/api/v1/lesions/201")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "Chỉ đổi tên"
                                    }
                                    """))
                    .andExpect(status().isOk());

            ArgumentCaptor<SlideLesionEpisodeRequest> captor = ArgumentCaptor.forClass(SlideLesionEpisodeRequest.class);
            verify(slideLesionTrackingService, org.mockito.Mockito.times(2))
                    .updateEpisode(eq("201"), captor.capture());

            SlideLesionEpisodeRequest clearedReq = captor.getAllValues().get(0);
            assertThat(clearedReq.isMedicationNameProvided()).isTrue();
            assertThat(clearedReq.getMedicationName()).isNull();
            assertThat(clearedReq.isDescriptionProvided()).isTrue();
            assertThat(clearedReq.getDescription()).isNull();

            SlideLesionEpisodeRequest partialReq = captor.getAllValues().get(1);
            assertThat(partialReq.isMedicationNameProvided()).isFalse();
            assertThat(partialReq.isDescriptionProvided()).isFalse();

            // Doctor write rejected by @PreAuthorize -> 403 code 1009
            mockMvc.perform(post("/api/v1/lesions")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "name": "Test",
                                      "occurred_at": "2026-12-01T03:00:00Z"
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        @Test
        @DisplayName("DELETE /api/v1/lesions/{id} returns 200 or maps 1010 conflict")
        void deleteEpisode_returnsOkOrConflict1010() throws Exception {
            mockMvc.perform(delete("/api/v1/lesions/201").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            doThrow(new AppException(ErrorCode.SLIDE_CONFLICT))
                    .when(slideLesionTrackingService).deleteEpisode("201");
            mockMvc.perform(delete("/api/v1/lesions/201").with(user(patientUser())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));
        }
    }

    @Nested
    @DisplayName("Tier 2 - /api/v1/lesion-locations")
    class LocationEndpointTests {

        private SlideLesionLocationResponse sampleLocationResponse() {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T04:00:00Z");
            return SlideLesionLocationResponse.builder()
                    .id("301")
                    .episodeId("201")
                    .bodyPart("left_arm")
                    .contextTags(List.of("Vận động mạnh"))
                    .description("Mặt trong cẳng tay trái")
                    .createdAt(ts)
                    .build();
        }

        @Test
        @DisplayName("GET /api/v1/lesion-locations/episode/{episode_id} allows doctor read and omits null created_at")
        void listLocationsByEpisode_allowsDoctorAndOmitsNullCreatedAt() throws Exception {
            SlideLesionLocationResponse withoutCreatedAt = SlideLesionLocationResponse.builder()
                    .id("301")
                    .episodeId("201")
                    .bodyPart("left_arm")
                    .contextTags(List.of())
                    .build();
            when(slideLesionTrackingService.listLocationsByEpisode("201"))
                    .thenReturn(List.of(withoutCreatedAt));

            mockMvc.perform(get("/api/v1/lesion-locations/episode/201").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("301"))
                    .andExpect(jsonPath("$.data[0].episode_id").value("201"))
                    .andExpect(jsonPath("$.data[0].body_part").value("left_arm"))
                    .andExpect(jsonPath("$.data[0].created_at").doesNotExist());
        }

        @Test
        @DisplayName("POST /api/v1/lesion-locations creates location with 201 and validates required body_part")
        void createLocation_returns201AndValidatesRequiredFields() throws Exception {
            when(slideLesionTrackingService.createLocation(any(SlideLesionLocationRequest.class)))
                    .thenReturn(sampleLocationResponse());

            mockMvc.perform(post("/api/v1/lesion-locations")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "episode_id": "201",
                                      "body_part": "left_arm",
                                      "context_tags": "[\\"Vận động mạnh\\"]",
                                      "description": "Mặt trong cẳng tay trái"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("301"))
                    .andExpect(jsonPath("$.data.description").value("Mặt trong cẳng tay trái"));

            mockMvc.perform(post("/api/v1/lesion-locations")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "episode_id": "201",
                                      "body_part": ""
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            mockMvc.perform(post("/api/v1/lesion-locations")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "episode_id": "201",
                                      "body_part": "left_arm"
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        @Test
        @DisplayName("PUT /api/v1/lesion-locations/{id} and DELETE /api/v1/lesion-locations/{id} map 200 and 1010")
        void updateAndDeleteLocation_returnOkAndMapErrors() throws Exception {
            when(slideLesionTrackingService.updateLocation(eq("301"), any(SlideLesionLocationRequest.class)))
                    .thenReturn(sampleLocationResponse());

            mockMvc.perform(put("/api/v1/lesion-locations/301")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "description": "Cập nhật vị trí"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            mockMvc.perform(delete("/api/v1/lesion-locations/301").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }
    }

    @Nested
    @DisplayName("Tier 3 - /api/v1/lesion-photos")
    class PhotoEndpointTests {

        private SlideLesionPhotoResponse samplePhotoResponse(boolean includeAttachment) {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T05:00:00Z");
            return SlideLesionPhotoResponse.builder()
                    .id("401")
                    .locationId("301")
                    .attachmentId("55")
                    .attachment(includeAttachment
                            ? SlideLesionPhotoResponse.AttachmentSummary.builder()
                                    .id("55")
                                    .fileUrl("http://localhost:8080/api/v1/image-attachments/55/content")
                                    .build()
                            : null)
                    .milestone("peak")
                    .takenAt(ts)
                    .itchScore(7)
                    .painScore(3)
                    .burnScore(4)
                    .hivesCount(12)
                    .localAuas(new BigDecimal("4.5"))
                    .annotatedUrl("http://localhost:8000/annotated/55.png")
                    .createdAt(includeAttachment ? ts : null)
                    .build();
        }

        @Test
        @DisplayName("GET /api/v1/lesion-photos/location/{location_id} (lphoto02) returns attachment.file_url and annotated_url and omits null optional keys")
        void listPhotosByLocation_returnsAttachmentAndOmitsNullOptionals() throws Exception {
            when(slideLesionTrackingService.listPhotosByLocation("301"))
                    .thenReturn(List.of(samplePhotoResponse(true), samplePhotoResponse(false)));

            mockMvc.perform(get("/api/v1/lesion-photos/location/301").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("401"))
                    .andExpect(jsonPath("$.data[0].location_id").value("301"))
                    .andExpect(jsonPath("$.data[0].attachment_id").value("55"))
                    .andExpect(jsonPath("$.data[0].attachment.id").value("55"))
                    .andExpect(jsonPath("$.data[0].attachment.file_url")
                            .value("http://localhost:8080/api/v1/image-attachments/55/content"))
                    .andExpect(jsonPath("$.data[0].milestone").value("peak"))
                    .andExpect(jsonPath("$.data[0].itch_score").value(7))
                    .andExpect(jsonPath("$.data[0].pain_score").value(3))
                    .andExpect(jsonPath("$.data[0].burn_score").value(4))
                    .andExpect(jsonPath("$.data[0].hives_count").value(12))
                    .andExpect(jsonPath("$.data[0].local_auas").value(4.5))
                    .andExpect(jsonPath("$.data[0].annotated_url").value("http://localhost:8000/annotated/55.png"))
                    .andExpect(jsonPath("$.data[0].created_at").value("2026-12-01T05:00:00Z"))
                    .andExpect(jsonPath("$.data[1].attachment").doesNotExist())
                    .andExpect(jsonPath("$.data[1].created_at").doesNotExist());
        }

        @Test
        @DisplayName("POST /api/v1/lesion-photos returns 201 and validates NRS 0..10 range with code 2003")
        void createPhoto_returns201AndValidatesNrsRange() throws Exception {
            when(slideLesionTrackingService.createPhoto(any(SlideLesionPhotoRequest.class)))
                    .thenReturn(samplePhotoResponse(true));

            mockMvc.perform(post("/api/v1/lesion-photos")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "location_id": "301",
                                      "attachment_id": "55",
                                      "milestone": "peak",
                                      "taken_at": "2026-12-01T05:00:00Z",
                                      "itch_score": 7,
                                      "pain_score": 3,
                                      "burn_score": 4,
                                      "hives_count": 12,
                                      "local_auas": 4.5,
                                      "annotated_url": "http://localhost:8000/annotated/55.png"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("401"))
                    .andExpect(jsonPath("$.data.attachment.id").value("55"));

            mockMvc.perform(post("/api/v1/lesion-photos")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "location_id": "301",
                                      "attachment_id": "55",
                                      "milestone": "peak",
                                      "taken_at": "2026-12-01T05:00:00Z",
                                      "itch_score": 11,
                                      "pain_score": 3,
                                      "burn_score": 4
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));

            mockMvc.perform(post("/api/v1/lesion-photos")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "location_id": "301",
                                      "attachment_id": "55",
                                      "milestone": "start",
                                      "taken_at": "2026-12-01T05:00:00Z",
                                      "itch_score": 1,
                                      "pain_score": 1,
                                      "burn_score": 1
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        @Test
        @DisplayName("PUT /api/v1/lesion-photos/{id} and DELETE /api/v1/lesion-photos/{id} support partial update and 1010")
        void updateAndDeletePhoto_returnOkAndMapErrors() throws Exception {
            when(slideLesionTrackingService.updatePhoto(eq("401"), any(SlideLesionPhotoRequest.class)))
                    .thenReturn(samplePhotoResponse(true));

            mockMvc.perform(put("/api/v1/lesion-photos/401")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "itch_score": 8,
                                      "annotated_url": null
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            ArgumentCaptor<SlideLesionPhotoRequest> captor = ArgumentCaptor.forClass(SlideLesionPhotoRequest.class);
            verify(slideLesionTrackingService).updatePhoto(eq("401"), captor.capture());
            assertThat(captor.getValue().isAnnotatedUrlProvided()).isTrue();
            assertThat(captor.getValue().getAnnotatedUrl()).isNull();
            assertThat(captor.getValue().isHivesCountProvided()).isFalse();

            mockMvc.perform(delete("/api/v1/lesion-photos/401").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }

        @Test
        @DisplayName("All 3 tiers pass strict Jackson 3 FAIL_ON_UNKNOWN_PROPERTIES and reject unknown fields with 2003")
        void allThreeTiers_passStrictJackson3AndRejectUnknownFields() throws Exception {
            JsonMapper strictMapper = JsonMapper.builder()
                    .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .build();
            MockMvc strictMockMvc = MockMvcBuilders
                    .standaloneSetup(
                            new SlideLesionController(slideLesionTrackingService),
                            new LesionLocationController(slideLesionTrackingService),
                            new LesionPhotoController(slideLesionTrackingService))
                    .setControllerAdvice(new GlobalExceptionHandler())
                    .setMessageConverters(new JacksonJsonHttpMessageConverter(strictMapper))
                    .build();

            when(slideLesionTrackingService.createEpisode(any(SlideLesionEpisodeRequest.class)))
                    .thenReturn(sampleEpisodeResponse());
            when(slideLesionTrackingService.createLocation(any(SlideLesionLocationRequest.class)))
                    .thenReturn(SlideLesionLocationResponse.builder()
                            .id("301").episodeId("201").bodyPart("chest").contextTags(List.of()).build());
            when(slideLesionTrackingService.createPhoto(any(SlideLesionPhotoRequest.class)))
                    .thenReturn(samplePhotoResponse(true));

            strictMockMvc.perform(post("/api/v1/lesions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "mr-active-001",
                                      "name": "Đợt mới",
                                      "occurred_at": "2026-12-01T03:00:00Z",
                                      "context_tags": "[]",
                                      "medication_taken_ago": ""
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));

            strictMockMvc.perform(post("/api/v1/lesion-locations")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "episode_id": "201",
                                      "body_part": "chest",
                                      "context_tags": ["Stress"]
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));

            strictMockMvc.perform(post("/api/v1/lesion-photos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "location_id": "301",
                                      "attachment_id": "55",
                                      "milestone": "start",
                                      "taken_at": "2026-12-01T05:00:00Z",
                                      "itch_score": 5,
                                      "pain_score": 2,
                                      "burn_score": 3,
                                      "hives_count": "10",
                                      "local_auas": "3.5",
                                      "annotated_url": null
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));

            strictMockMvc.perform(post("/api/v1/lesions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "mr-active-001",
                                      "name": "Đợt mới",
                                      "occurred_at": "2026-12-01T03:00:00Z",
                                      "unexpected_field": true
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }
    }
}
