package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.lesion.dto.CreateLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.LesionPhotoResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionPhotoRequest;
import com.example.drmayday.features.lesion.service.LesionPhotoService;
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
class LesionPhotoControllerTest {

    private static final String BASE = "/api/v1/lesion-photos";

    @Mock private LesionPhotoService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new LesionPhotoController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static LesionPhotoResponse sample() {
        return LesionPhotoResponse.builder()
                .photoId(71L)
                .attachmentId(41L)
                .episodeId(11L)
                .attachment(new LesionPhotoResponse.AttachmentLink(41L, null))
                .build();
    }

    @Nested
    @DisplayName("LESION_CREATE_LESION_PHOTO")
    class Create {

        @Test
        @DisplayName("[Happy Path] Creates a photo and omits optional null fields")
        void createLesionPhoto_validRequest_returnsCreated() throws Exception {
            when(service.createLesionPhoto(any())).thenReturn(sample());

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"attachment_id\":\"41\",\"episode_id\":\"11\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.photo_id").value(71))
                    .andExpect(jsonPath("$.data.location_id").doesNotExist())
                    .andExpect(jsonPath("$.data.attachment.attachment_id").value(41))
                    .andExpect(jsonPath("$.data.attachment.file_url").doesNotExist());
        }

        @Test
        @DisplayName("[Alternate Path] Delegates an empty body as an empty request DTO")
        void createLesionPhoto_emptyBody_delegatesEmptyRequest() throws Exception {
            when(service.createLesionPhoto(any())).thenReturn(sample());

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isCreated());

            verify(service).createLesionPhoto(new CreateLesionPhotoRequest());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects malformed JSON and timestamps without offsets")
        void createLesionPhoto_invalidJsonOrTimestamp_returnsBadRequest() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{bad"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"captured_at\":\"2026-11-29T10:00:00\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }
    }

    @Nested
    @DisplayName("LESION_GET_LESION_PHOTOS")
    class GetList {

        @Test
        @DisplayName("[Happy Path] Returns photos filtered by location and episode")
        void getLesionPhotos_validFilters_returnsList() throws Exception {
            when(service.getLesionPhotos("31", "11")).thenReturn(List.of(sample()));

            mockMvc.perform(get(BASE).param("location_id", "31").param("episode_id", "11"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].photo_id").value(71));
        }

        @Test
        @DisplayName("[Unhappy Path] Delegates missing filters for required-parameter validation")
        void getLesionPhotos_missingFilters_returnsBadRequest() throws Exception {
            when(service.getLesionPhotos(null, null))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu bộ lọc"));

            mockMvc.perform(get(BASE))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("LESION_EDIT_LESION_PHOTO")
    class Edit {

        @Test
        @DisplayName("[Happy Path] Returns the updated photo")
        void editLesionPhoto_validRequest_returnsUpdated() throws Exception {
            when(service.editLesionPhoto(eq("71"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/71").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"progression_stage\":\"peak\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.photo_id").value(71));
        }

        @Test
        @DisplayName("[Alternate Path] Delegates an empty body as an empty request DTO")
        void editLesionPhoto_emptyBody_delegatesEmptyRequest() throws Exception {
            when(service.editLesionPhoto(eq("71"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/71").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            verify(service).editLesionPhoto("71", new UpdateLesionPhotoRequest());
        }

        @Test
        @DisplayName("[Exception Path] Returns not found when the photo does not exist")
        void editLesionPhoto_missingPhoto_returnsNotFound() throws Exception {
            when(service.editLesionPhoto(eq("71"), any()))
                    .thenThrow(new AppException(ErrorCode.LESION_PHOTO_NOT_FOUND));

            mockMvc.perform(put(BASE + "/71").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("7003"));
        }
    }

    @Nested
    @DisplayName("LESION_DELETE_LESION_PHOTO")
    class Delete {

        @Test
        @DisplayName("[Happy Path] Deletes photo metadata and returns success")
        void deleteLesionPhoto_existingPhoto_returnsSuccess() throws Exception {
            mockMvc.perform(delete(BASE + "/71"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Xóa ảnh tổn thương thành công"))
                    .andExpect(jsonPath("$.data").doesNotExist());
            verify(service).deleteLesionPhoto("71");
        }

        @Test
        @DisplayName("[Exception Path] Forbids deleting another patient's photo")
        void deleteLesionPhoto_foreignPatient_returnsForbidden() throws Exception {
            doThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA))
                    .when(service).deleteLesionPhoto("71");

            mockMvc.perform(delete(BASE + "/71"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));
        }
    }
}
