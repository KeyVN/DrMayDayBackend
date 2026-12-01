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
                .photoId("71")
                .attachmentId("41")
                .episodeId("11")
                .attachment(new LesionPhotoResponse.AttachmentLink("41", null))
                .build();
    }

    @Nested
    @DisplayName("LESION_CREATE_LESION_PHOTO")
    class Create {

        @Test
        @DisplayName("[Happy Path] Trả 201, mã 1001 và bỏ trường null cả trong attachment")
        void returnsCreated() throws Exception {
            when(service.createLesionPhoto(any())).thenReturn(sample());

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"attachment_id\":\"41\",\"episode_id\":\"11\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.photo_id").value("71"))
                    .andExpect(jsonPath("$.data.location_id").doesNotExist())
                    .andExpect(jsonPath("$.data.attachment.attachment_id").value("41"))
                    .andExpect(jsonPath("$.data.attachment.duong_dan_url").doesNotExist());
        }

        @Test
        @DisplayName("[Alternate Path] Không có body thì service nhận DTO rỗng")
        void passesEmptyRequest() throws Exception {
            when(service.createLesionPhoto(any())).thenReturn(sample());

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isCreated());

            verify(service).createLesionPhoto(new CreateLesionPhotoRequest());
        }

        @Test
        @DisplayName("[Unhappy Path] JSON hỏng trả 2003, thời điểm không có offset (sai kiểu) trả 2002")
        void rejectsMalformedInput() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{bad"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"thoi_diem_chup\":\"2026-11-29T10:00:00\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }
    }

    @Nested
    @DisplayName("LESION_GET_LESION_PHOTOS")
    class GetList {

        @Test
        @DisplayName("[Happy Path] Chuyển location_id và episode_id vào service, trả 1000")
        void returnsList() throws Exception {
            when(service.getLesionPhotos("31", "11")).thenReturn(List.of(sample()));

            mockMvc.perform(get(BASE).param("location_id", "31").param("episode_id", "11"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].photo_id").value("71"));
        }

        @Test
        @DisplayName("[Unhappy Path] Không có query vẫn vào service để trả 2001")
        void delegatesMissingFilters() throws Exception {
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
        @DisplayName("[Happy Path] Trả 1000 và ảnh sau khi sửa")
        void returnsUpdated() throws Exception {
            when(service.editLesionPhoto(eq("71"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/71").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"moc_tien_trien\":\"peak\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.photo_id").value("71"));
        }

        @Test
        @DisplayName("[Alternate Path] Không có body thì service nhận DTO rỗng")
        void passesEmptyRequest() throws Exception {
            when(service.editLesionPhoto(eq("71"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/71").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            verify(service).editLesionPhoto("71", new UpdateLesionPhotoRequest());
        }

        @Test
        @DisplayName("[Exception Path] Ảnh không có trả 404 7003")
        void returnsNotFound() throws Exception {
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
        @DisplayName("[Happy Path] Trả 1000 với thông báo xóa thành công")
        void returnsSuccess() throws Exception {
            mockMvc.perform(delete(BASE + "/71"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Xóa ảnh tổn thương thành công"))
                    .andExpect(jsonPath("$.data").doesNotExist());
            verify(service).deleteLesionPhoto("71");
        }

        @Test
        @DisplayName("[Exception Path] Không phải chủ trả 403 3106")
        void returnsForbidden() throws Exception {
            doThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA))
                    .when(service).deleteLesionPhoto("71");

            mockMvc.perform(delete(BASE + "/71"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));
        }
    }
}
