package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.lesion.dto.LesionLocationResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionLocationRequest;
import com.example.drmayday.features.lesion.service.LesionLocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.Mockito.doThrow;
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

    @Mock private LesionLocationService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new LesionLocationController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static LesionLocationResponse sample() {
        return LesionLocationResponse.builder().locationId(31L).episodeId(11L).bodyLocation("Arm").build();
    }

    @Nested
    @DisplayName("LESION_CREATE_LESION_LOCATION")
    class Create {

        @Test
        @DisplayName("[Happy Path] Creates a location and omits optional null fields")
        void createLesionLocation_validRequest_returnsCreated() throws Exception {
            when(service.createLesionLocation(any())).thenReturn(sample());

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"episode_id\":\"11\",\"body_location\":\"Arm\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.location_id").value(31))
                    .andExpect(jsonPath("$.data.episode_id").value(11))
                    .andExpect(jsonPath("$.data.related_medicine_name").doesNotExist());
        }

        @Test
        @DisplayName("[Alternate Path] Delegates an empty body as an empty request DTO")
        void createLesionLocation_emptyBody_delegatesEmptyRequest() throws Exception {
            when(service.createLesionLocation(any()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu episode_id"));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
            // any() also matches null, so pin that the service really gets an object
            verify(service).createLesionLocation(notNull());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects malformed JSON")
        void createLesionLocation_malformedJson_returnsBadRequest() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{bad"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects a timestamp with an invalid format")
        void createLesionLocation_invalidTimestamp_returnsInvalidType() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"episode_id\":\"11\",\"onset_at\":\"yesterday\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"))
                    .andExpect(jsonPath("$.message")
                            .value("Giá trị của trường onset_at không đúng kiểu dữ liệu"));
        }
    }

    @Nested
    @DisplayName("LESION_GET_LESION_LOCATIONS")
    class GetList {

        @Test
        @DisplayName("[Happy Path] Returns locations for an accessible episode")
        void getLesionLocations_accessibleEpisode_returnsList() throws Exception {
            when(service.getLesionLocations("11")).thenReturn(List.of(sample()));

            mockMvc.perform(get(BASE).param("episode_id", "11"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].location_id").value(31));
        }

        @Test
        @DisplayName("[Unhappy Path] Delegates a missing episode ID for required-parameter validation")
        void getLesionLocations_missingEpisodeId_returnsBadRequest() throws Exception {
            when(service.getLesionLocations(isNull()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu episode_id"));

            mockMvc.perform(get(BASE))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("LESION_EDIT_LESION_LOCATION")
    class Edit {

        @Test
        @DisplayName("[Happy Path] Returns the updated location")
        void editLesionLocation_validRequest_returnsUpdated() throws Exception {
            when(service.editLesionLocation(eq("31"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/31").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"body_location\":\"Arm\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.location_id").value(31));
        }

        // covers: AC-5
        @Test
        @DisplayName("[Alternate Path] Delegates an empty body as an empty request DTO")
        void editLesionLocation_emptyBody_delegatesEmptyRequest() throws Exception {
            when(service.editLesionLocation(eq("31"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/31").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            verify(service).editLesionLocation("31", new UpdateLesionLocationRequest());
        }

        // covers: AC-2
        @Test
        @DisplayName("[Unhappy Path] Rejects malformed JSON")
        void editLesionLocation_malformedJson_returnsBadRequest() throws Exception {
            mockMvc.perform(put(BASE + "/31").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Exception Path] Returns not found when the location does not exist")
        void editLesionLocation_missingLocation_returnsNotFound() throws Exception {
            when(service.editLesionLocation(eq("31"), any()))
                    .thenThrow(new AppException(ErrorCode.LESION_LOCATION_NOT_FOUND));

            mockMvc.perform(put(BASE + "/31").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("7002"));
        }
    }

    @Nested
    @DisplayName("LESION_DELETE_LESION_LOCATION")
    class Delete {

        @Test
        @DisplayName("[Happy Path] Deletes a location and returns success")
        void deleteLesionLocation_existingLocation_returnsSuccess() throws Exception {
            mockMvc.perform(delete(BASE + "/31"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Xóa vị trí thành công"))
                    .andExpect(jsonPath("$.data").doesNotExist());
            verify(service).deleteLesionLocation("31");
        }

        @Test
        @DisplayName("[Exception Path] Returns conflict when photos still reference the location")
        void deleteLesionLocation_locationHasPhotos_returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.EPISODE_HAS_CHILD_DATA, "Vị trí tổn thương vẫn còn ảnh đính kèm"))
                    .when(service).deleteLesionLocation("31");

            mockMvc.perform(delete(BASE + "/31"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("7009"));
        }
    }
}
