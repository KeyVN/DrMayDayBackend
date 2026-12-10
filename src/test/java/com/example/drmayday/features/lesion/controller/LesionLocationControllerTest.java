package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationResponse;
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
class LesionLocationControllerTest {

    private static final String BASE = "/api/v1/lesion-locations";

    private MockMvc mockMvc;

    @Mock
    private SlideLesionTrackingService slideLesionTrackingService;

    @InjectMocks
    private LesionLocationController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static SlideLesionLocationResponse sampleLocation() {
        return SlideLesionLocationResponse.builder()
                .id("301")
                .episodeId("201")
                .bodyPart("Cánh tay phải")
                .contextTags(List.of("Sau ăn"))
                .medicationName("Cetirizine")
                .medicationTakenAgo(BigDecimal.valueOf(2))
                .medicationUnit("hour")
                .build();
    }

    @Nested
    @DisplayName("Dual-compat path and query routes")
    class DualCompatRoutes {

        @Test
        @DisplayName("[Happy Path] Supports both /episode/{episode_id} and ?episode_id=... query")
        void listLocations_supportsPathAndQuery() throws Exception {
            when(slideLesionTrackingService.listLocationsByEpisode("201"))
                    .thenReturn(List.of(sampleLocation()));

            mockMvc.perform(get(BASE + "/episode/201"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("301"));

            mockMvc.perform(get(BASE).param("episode_id", "201"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].body_part").value("Cánh tay phải"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing episode_id on query route returns 2001")
        void listLocations_missingQueryParam_returns2001() throws Exception {
            mockMvc.perform(get(BASE))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Happy Path] Accepts upstream English body aliases on create and update")
        void createAndUpdate_acceptsEnglishAliases() throws Exception {
            when(slideLesionTrackingService.createLocation(any())).thenReturn(sampleLocation());
            when(slideLesionTrackingService.updateLocation(eq("301"), any())).thenReturn(sampleLocation());

            mockMvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "episode_id": "201",
                                      "body_location": "Cánh tay phải",
                                      "occurrence_context": "Sau ăn",
                                      "other_occurrence_context": "Nắng nóng",
                                      "related_medicine_name": "Cetirizine",
                                      "medication_duration_before_onset": "2",
                                      "time_unit": "hour"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));

            ArgumentCaptor<SlideLesionLocationRequest> captor = ArgumentCaptor.forClass(SlideLesionLocationRequest.class);
            verify(slideLesionTrackingService).createLocation(captor.capture());
            assertEquals("Cánh tay phải", captor.getValue().getBodyPart());
            assertEquals(List.of("Sau ăn"), captor.getValue().getContextTags());
            assertEquals("Cetirizine", captor.getValue().getMedicationName());
            assertEquals(0, BigDecimal.valueOf(2).compareTo(captor.getValue().getMedicationTakenAgo()));

            mockMvc.perform(put(BASE + "/301")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"body_location\":\"Cổ tay\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            when(slideLesionTrackingService.listLocationsByEpisode("999"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));
            mockMvc.perform(get(BASE).param("episode_id", "999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));

            mockMvc.perform(delete(BASE + "/301"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }
    }
}
