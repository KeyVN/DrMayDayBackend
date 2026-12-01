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
        return LesionLocationResponse.builder().locationId("31").episodeId("11").bodyLocation("Canh tay").build();
    }

    @Nested
    @DisplayName("LESION_CREATE_LESION_LOCATION")
    class Create {

        @Test
        @DisplayName("[Happy Path] Trả 201, mã 1001 và bỏ trường null")
        void returnsCreated() throws Exception {
            when(service.createLesionLocation(any())).thenReturn(sample());

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"episode_id\":\"11\",\"vi_tri_co_the\":\"Canh tay\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.location_id").value("31"))
                    .andExpect(jsonPath("$.data.episode_id").value("11"))
                    .andExpect(jsonPath("$.data.ten_thuoc_lien_quan").doesNotExist());
        }

        @Test
        @DisplayName("[Alternate Path] Không có body thì service nhận DTO rỗng")
        void passesEmptyRequest() throws Exception {
            when(service.createLesionLocation(any()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu episode_id"));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
            // any() also matches null, so pin that the service really gets an object
            verify(service).createLesionLocation(notNull());
        }

        @Test
        @DisplayName("[Unhappy Path] JSON hỏng trả 2003")
        void rejectsMalformedJson() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{bad"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Unhappy Path] Thời điểm sai định dạng trả 2002 và nêu tên trường")
        void rejectsBadTimestamp() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"episode_id\":\"11\",\"thoi_diem_xuat_hien\":\"hom qua\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"))
                    .andExpect(jsonPath("$.message")
                            .value("Giá trị của trường thoi_diem_xuat_hien không đúng kiểu dữ liệu"));
        }
    }

    @Nested
    @DisplayName("LESION_GET_LESION_LOCATIONS")
    class GetList {

        @Test
        @DisplayName("[Happy Path] Trả 1000 và mảng vị trí")
        void returnsList() throws Exception {
            when(service.getLesionLocations("11")).thenReturn(List.of(sample()));

            mockMvc.perform(get(BASE).param("episode_id", "11"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].location_id").value("31"));
        }

        @Test
        @DisplayName("[Unhappy Path] Thiếu episode_id vẫn vào service để trả 2001")
        void delegatesMissingParameter() throws Exception {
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
        @DisplayName("[Happy Path] Trả 1000 và vị trí sau khi sửa")
        void returnsUpdated() throws Exception {
            when(service.editLesionLocation(eq("31"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/31").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"vi_tri_co_the\":\"Canh tay\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.location_id").value("31"));
        }

        // covers: AC-5
        @Test
        @DisplayName("[Alternate Path] Không có body thì service nhận DTO rỗng, không phải null")
        void passesEmptyRequest() throws Exception {
            when(service.editLesionLocation(eq("31"), any())).thenReturn(sample());

            mockMvc.perform(put(BASE + "/31").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            verify(service).editLesionLocation("31", new UpdateLesionLocationRequest());
        }

        // covers: AC-2
        @Test
        @DisplayName("[Unhappy Path] JSON hỏng trả 2003")
        void rejectsMalformedJson() throws Exception {
            mockMvc.perform(put(BASE + "/31").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Exception Path] Vị trí không có trả 404 7002")
        void returnsNotFound() throws Exception {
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
        @DisplayName("[Happy Path] Trả 1000 với thông báo xóa thành công")
        void returnsSuccess() throws Exception {
            mockMvc.perform(delete(BASE + "/31"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Xóa vị trí thành công"))
                    .andExpect(jsonPath("$.data").doesNotExist());
            verify(service).deleteLesionLocation("31");
        }

        @Test
        @DisplayName("[Exception Path] Còn ảnh trả 409 7009")
        void returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.EPISODE_HAS_CHILD_DATA, "Vị trí tổn thương vẫn còn ảnh đính kèm"))
                    .when(service).deleteLesionLocation("31");

            mockMvc.perform(delete(BASE + "/31"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("7009"));
        }
    }
}
