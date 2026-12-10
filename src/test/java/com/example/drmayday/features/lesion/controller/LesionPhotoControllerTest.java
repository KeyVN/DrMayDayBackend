package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoResponse;
import com.example.drmayday.features.lesion.service.SlideLesionTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class LesionPhotoControllerTest {

    private static final String BASE = "/api/v1/lesion-photos";

    private MockMvc mockMvc;

    @Mock
    private SlideLesionTrackingService slideLesionTrackingService;

    @InjectMocks
    private LesionPhotoController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static SlideLesionPhotoResponse samplePhoto() {
        return SlideLesionPhotoResponse.builder()
                .id("401")
                .locationId("301")
                .attachmentId("101")
                .milestone("peak")
                .takenAt(OffsetDateTime.parse("2026-12-01T08:00:00Z"))
                .itchScore(6)
                .painScore(2)
                .burnScore(3)
                .hivesCount(10)
                .localAuas(BigDecimal.valueOf(11))
                .build();
    }

    @Nested
    @DisplayName("Dual-compat path and query routes")
    class DualCompatRoutes {

        @Test
        @DisplayName("[Happy Path] Supports /location/{id}, ?location_id=..., and ?episode_id=...")
        void listPhotos_supportsPathAndQuery() throws Exception {
            when(slideLesionTrackingService.listPhotosByLocation("301"))
                    .thenReturn(List.of(samplePhoto()));
            when(slideLesionTrackingService.listPhotosByEpisode("201"))
                    .thenReturn(List.of(samplePhoto()));

            mockMvc.perform(get(BASE + "/location/301"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("401"));

            mockMvc.perform(get(BASE).param("location_id", "301"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].milestone").value("peak"));

            mockMvc.perform(get(BASE).param("episode_id", "201"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].attachment_id").value("101"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing both location_id and episode_id returns 2001")
        void listPhotos_missingQueryParams_returns2001() throws Exception {
            mockMvc.perform(get(BASE))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Happy Path] Accepts upstream English/NRS body aliases on create and update")
        void createAndUpdate_acceptsAliases() throws Exception {
            when(slideLesionTrackingService.createPhoto(any())).thenReturn(samplePhoto());
            when(slideLesionTrackingService.updatePhoto(eq("401"), any())).thenReturn(samplePhoto());

            mockMvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "location_id": "301",
                                      "attachment_id": "101",
                                      "progression_stage": "peak",
                                      "captured_at": "2026-12-01T08:00:00Z",
                                      "diem_ngua_nrs": 6,
                                      "diem_dau_nrs": 2,
                                      "diem_bong_rat_nrs": 3,
                                      "wheal_count": 10,
                                      "local_auas_index": 11
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));

            ArgumentCaptor<SlideLesionPhotoRequest> captor = ArgumentCaptor.forClass(SlideLesionPhotoRequest.class);
            verify(slideLesionTrackingService).createPhoto(captor.capture());
            assertEquals("peak", captor.getValue().getMilestone());
            assertEquals(6, captor.getValue().getItchScore());
            assertEquals(10, captor.getValue().getHivesCount());

            mockMvc.perform(put(BASE + "/401")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"progression_stage\":\"normal\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            when(slideLesionTrackingService.listPhotosByEpisode("999"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));
            mockMvc.perform(get(BASE).param("episode_id", "999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));

            mockMvc.perform(delete(BASE + "/401"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }
    }
}
