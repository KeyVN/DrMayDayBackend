package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.AcuteLesionDetail;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.entity.WhealFeature;
import com.example.drmayday.entity.WhealLesionDetail;
import com.example.drmayday.features.medicalrecord.dto.AddLesionDetailsBulkRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailItemRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailResponse;
import com.example.drmayday.features.medicalrecord.dto.UpdateLesionDetailRequest;
import com.example.drmayday.features.medicalrecord.service.impl.LesionDetailsServiceImpl;
import com.example.drmayday.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LesionDetailsServiceImplTest {

    @Mock
    private MedicalVisitRepository medicalVisitRepository;

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    @Mock
    private AcuteLesionDetailRepository acuteLesionDetailRepository;

    @Mock
    private WhealLesionDetailRepository whealLesionDetailRepository;

    @Mock
    private WhealFeatureRepository whealFeatureRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private LesionDetailsServiceImpl lesionDetailsService;

    @Nested
    @DisplayName("MEDICAL_RECORDS_ADD_LESION_DETAILS_BULK")
    class AddLesionDetailsBulkTests {

        @Test
        @DisplayName("[Happy Path] Valid CAP details are persisted and returned")
        void addLesionDetailsBulk_validCapRequest_returnsSavedDetails() {
            MedicalVisit visit = MedicalVisit.builder()
                    .medicalVisitId(1L)
                    .medicalRecordType("CAP")
                    .build();

            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(visit));
            when(acuteLesionDetailRepository.save(any(AcuteLesionDetail.class))).thenAnswer(i -> {
                AcuteLesionDetail entity = i.getArgument(0);
                entity.setAcuteLesionDetailId(101L);
                return entity;
            });

            AddLesionDetailsBulkRequest req = AddLesionDetailsBulkRequest.builder()
                    .examId("1")
                    .items(List.of(
                            LesionDetailItemRequest.builder()
                                    .viTriTonThuong("Chi trên")
                                    .loaiTonThuong("San phu")
                                    .kichThuocMm(BigDecimal.valueOf(20))
                                    .build()
                    ))
                    .build();

            List<LesionDetailResponse> res = lesionDetailsService.addLesionDetailsBulk(req);

            assertNotNull(res);
            assertEquals(1, res.size());
            assertEquals(101L, res.get(0).getLesionDetailId());
            assertEquals("CAP", res.get(0).getLoaiBenhAn());
            assertEquals("Chi trên", res.get(0).getViTriTonThuong());
            verify(acuteLesionDetailRepository).save(any(AcuteLesionDetail.class));
        }

        @Test
        @DisplayName("[Alternate Path] Valid MAN details are persisted with their feature")
        void addLesionDetailsBulk_validManRequest_returnsSavedDetails() {
            MedicalVisit visit = MedicalVisit.builder()
                    .medicalVisitId(2L)
                    .medicalRecordType("MAN")
                    .build();

            WhealFeature feature = WhealFeature.builder()
                    .whealFeatureId(5L)
                    .name("Hình tròn")
                    .build();

            when(medicalVisitRepository.findById(2L)).thenReturn(Optional.of(visit));
            when(whealFeatureRepository.findById(5L)).thenReturn(Optional.of(feature));
            when(whealLesionDetailRepository.save(any(WhealLesionDetail.class))).thenAnswer(i -> {
                WhealLesionDetail entity = i.getArgument(0);
                entity.setWhealLesionDetailId(202L);
                return entity;
            });

            AddLesionDetailsBulkRequest req = AddLesionDetailsBulkRequest.builder()
                    .examId("2")
                    .items(List.of(
                            LesionDetailItemRequest.builder()
                                    .maDacDiemSanPhu("5")
                                    .giaTriGhiNhan("Nhẹ")
                                    .viTriGhiNhan("Thân mình")
                                    .build()
                    ))
                    .build();

            List<LesionDetailResponse> res = lesionDetailsService.addLesionDetailsBulk(req);

            assertNotNull(res);
            assertEquals(1, res.size());
            assertEquals(202L, res.get(0).getLesionDetailId());
            assertEquals("MAN", res.get(0).getLoaiBenhAn());
            assertEquals("Hình tròn", res.get(0).getTenDacDiem());
            verify(whealLesionDetailRepository).save(any(WhealLesionDetail.class));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_GET_LIST_LESION_DETAILS")
    class GetListLesionDetailsTests {

        @Test
        @DisplayName("[Happy Path] Existing CAP details are returned in the list")
        void getListLesionDetails_existingCapDetails_returnsList() {
            MedicalVisit visit = MedicalVisit.builder()
                    .medicalVisitId(1L)
                    .medicalRecordType("CAP")
                    .build();
            AcuteLesionDetail detail = AcuteLesionDetail.builder()
                    .acuteLesionDetailId(101L)
                    .medicalVisitId(1L)
                    .location("Mặt")
                    .build();

            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(visit));
            when(acuteLesionDetailRepository.findByMedicalVisitId(1L)).thenReturn(List.of(detail));

            List<LesionDetailResponse> result = lesionDetailsService.getListLesionDetails("1");

            assertEquals(1, result.size());
            assertEquals(101L, result.get(0).getLesionDetailId());
            assertEquals("Mặt", result.get(0).getViTriTonThuong());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing exam returns exam-not-found error")
        void getListLesionDetails_missingExam_throwsNotFound() {
            when(medicalVisitRepository.findById(99L)).thenReturn(Optional.empty());

            AppException ex = assertThrows(AppException.class, () -> lesionDetailsService.getListLesionDetails("99"));
            assertEquals(ErrorCode.EXAM_NOT_FOUND, ex.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_UPDATE_LESION_DETAIL")
    class UpdateLesionDetailTests {

        @Test
        @DisplayName("[Happy Path] Existing CAP detail is updated and returned")
        void updateLesionDetail_existingCapDetail_returnsUpdatedDetail() {
            AcuteLesionDetail entity = AcuteLesionDetail.builder()
                    .acuteLesionDetailId(101L)
                    .medicalVisitId(1L)
                    .location("Mặt")
                    .build();

            when(acuteLesionDetailRepository.findById(101L)).thenReturn(Optional.of(entity));
            when(acuteLesionDetailRepository.save(any(AcuteLesionDetail.class))).thenAnswer(i -> i.getArgument(0));

            UpdateLesionDetailRequest req = UpdateLesionDetailRequest.builder()
                    .viTriTonThuong("Toàn thân")
                    .kichThuocMm(BigDecimal.valueOf(30))
                    .build();

            LesionDetailResponse res = lesionDetailsService.updateLesionDetail("101", "CAP", req);

            assertNotNull(res);
            assertEquals(101L, res.getLesionDetailId());
            assertEquals("Toàn thân", res.getViTriTonThuong());
            verify(acuteLesionDetailRepository).save(any(AcuteLesionDetail.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing detail returns lesion-detail-not-found error")
        void updateLesionDetail_missingDetail_throwsNotFound() {
            when(acuteLesionDetailRepository.findById(999L)).thenReturn(Optional.empty());

            UpdateLesionDetailRequest req = UpdateLesionDetailRequest.builder().build();

            AppException ex = assertThrows(AppException.class, () ->
                    lesionDetailsService.updateLesionDetail("999", "CAP", req));
            assertEquals(ErrorCode.LESION_DETAIL_NOT_FOUND, ex.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_DELETE_LESION_DETAIL")
    class DeleteLesionDetailTests {

        @Test
        @DisplayName("[Happy Path] Existing CAP detail is deleted")
        void deleteLesionDetail_existingCapDetail_deletesDetail() {
            when(acuteLesionDetailRepository.findById(101L)).thenReturn(Optional.of(
                    AcuteLesionDetail.builder().acuteLesionDetailId(101L).build()));
            doNothing().when(acuteLesionDetailRepository).deleteById(101L);

            assertDoesNotThrow(() -> lesionDetailsService.deleteLesionDetail("101", "CAP"));
            verify(acuteLesionDetailRepository).deleteById(101L);
        }

        @Test
        @DisplayName("[Unhappy Path] Partial update compares minimum_size_mm against persisted maximum_size_mm and blocks closed records")
        void updateLesionDetail_partialMinExceedsPersistedMax_throwsInvalidParameterValue() {
            AcuteLesionDetail entity = AcuteLesionDetail.builder()
                    .acuteLesionDetailId(101L)
                    .medicalVisitId(1L)
                    .maximumSizeMm(BigDecimal.valueOf(10))
                    .build();
            when(acuteLesionDetailRepository.findById(101L)).thenReturn(Optional.of(entity));
            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(
                    MedicalVisit.builder().medicalVisitId(1L).medicalRecordId(11L).build()));
            when(medicalRecordRepository.findById(11L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(11L).status("in_progress").build()));

            UpdateLesionDetailRequest req = UpdateLesionDetailRequest.builder()
                    .minimumSizeMm(BigDecimal.valueOf(15))
                    .build();

            AppException ex = assertThrows(AppException.class, () ->
                    lesionDetailsService.updateLesionDetail("101", "CAP", req));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, ex.getErrorCode());

            when(medicalRecordRepository.findById(11L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(11L).status("completed").build()));
            assertEquals(ErrorCode.SLIDE_CONFLICT, assertThrows(AppException.class, () ->
                    lesionDetailsService.updateLesionDetail("101", "CAP",
                            UpdateLesionDetailRequest.builder().minimumSizeMm(BigDecimal.valueOf(5)).build())).getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Unsupported record type returns validation error")
        void deleteLesionDetail_unsupportedRecordType_throwsBadRequest() {
            AppException ex = assertThrows(AppException.class, () ->
                    lesionDetailsService.deleteLesionDetail("101", "UNKNOWN"));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, ex.getErrorCode());
        }
    }
}
