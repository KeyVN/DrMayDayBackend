package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.medicalrecord.dto.AddLesionDetailsBulkRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailItemRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailResponse;
import com.example.drmayday.features.medicalrecord.dto.UpdateLesionDetailRequest;
import com.example.drmayday.features.medicalrecord.service.LesionDetailsService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class LesionDetailsControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private LesionDetailsService lesionDetailsService;

    @InjectMocks
    private LesionDetailsController lesionDetailsController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(lesionDetailsController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_ADD_LESION_DETAILS_BULK")
    class AddLesionDetailsBulkTests {

        @Test
        @DisplayName("[Happy Path] Valid lesion details return the created list")
        void addLesionDetailsBulk_validRequest_returnsCreatedList() throws Exception {
            AddLesionDetailsBulkRequest req = AddLesionDetailsBulkRequest.builder()
                    .examId("1")
                    .items(List.of(
                            LesionDetailItemRequest.builder()
                                    .viTriTonThuong("Mặt")
                                    .loaiTonThuong("San phu")
                                    .kichThuocMm(BigDecimal.valueOf(15))
                                    .build()
                    ))
                    .build();

            LesionDetailResponse res = LesionDetailResponse.builder()
                    .lesionDetailId("101")
                    .examId("1")
                    .loaiBenhAn("CAP")
                    .viTriTonThuong("Mặt")
                    .build();

            when(lesionDetailsService.addLesionDetailsBulk(any(AddLesionDetailsBulkRequest.class)))
                    .thenReturn(List.of(res));

            mockMvc.perform(post("/api/v1/lesion-details")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data[0].lesion_detail_id").value("101"));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_GET_LIST_LESION_DETAILS")
    class GetListLesionDetailsTests {

        @Test
        @DisplayName("[Happy Path] Existing findings return the lesion detail list")
        void getListLesionDetails_existingFindings_returnsList() throws Exception {
            LesionDetailResponse res = LesionDetailResponse.builder()
                    .lesionDetailId("101")
                    .examId("1")
                    .loaiBenhAn("CAP")
                    .build();

            when(lesionDetailsService.getListLesionDetails("1"))
                    .thenReturn(List.of(res));

            mockMvc.perform(get("/api/v1/lesion-details").param("exam_id", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].lesion_detail_id").value("101"));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_UPDATE_LESION_DETAIL")
    class UpdateLesionDetailTests {

        @Test
        @DisplayName("[Happy Path] Valid update returns the updated lesion detail")
        void updateLesionDetail_validRequest_returnsUpdatedDetail() throws Exception {
            UpdateLesionDetailRequest req = UpdateLesionDetailRequest.builder()
                    .viTriTonThuong("Toàn thân")
                    .kichThuocMm(BigDecimal.valueOf(25))
                    .build();

            LesionDetailResponse res = LesionDetailResponse.builder()
                    .lesionDetailId("101")
                    .examId("1")
                    .loaiBenhAn("CAP")
                    .viTriTonThuong("Toàn thân")
                    .build();

            when(lesionDetailsService.updateLesionDetail(eq("101"), eq("CAP"), any(UpdateLesionDetailRequest.class)))
                    .thenReturn(res);

            mockMvc.perform(put("/api/v1/lesion-details/101")
                            .param("loai_benh_an", "CAP")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.vi_tri_ton_thuong").value("Toàn thân"));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_DELETE_LESION_DETAIL")
    class DeleteLesionDetailTests {

        @Test
        @DisplayName("[Happy Path] Existing lesion detail is deleted successfully")
        void deleteLesionDetail_existingDetail_returnsSuccess() throws Exception {
            doNothing().when(lesionDetailsService).deleteLesionDetail("101", "CAP");

            mockMvc.perform(delete("/api/v1/lesion-details/101")
                            .param("loai_benh_an", "CAP"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing lesion detail returns not found")
        void deleteLesionDetail_missingDetail_returnsNotFound() throws Exception {
            org.mockito.Mockito.doThrow(new AppException(ErrorCode.LESION_DETAIL_NOT_FOUND, "Lesion detail not found"))
                    .when(lesionDetailsService).deleteLesionDetail("999", "CAP");

            mockMvc.perform(delete("/api/v1/lesion-details/999")
                            .param("loai_benh_an", "CAP"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("7010"));
        }
    }
}
