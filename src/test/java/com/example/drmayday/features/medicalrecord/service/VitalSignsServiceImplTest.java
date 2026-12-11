package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.entity.VitalSign;
import com.example.drmayday.features.medicalrecord.dto.AddVitalSignsRequest;
import com.example.drmayday.features.medicalrecord.dto.VitalSignsResponse;
import com.example.drmayday.features.medicalrecord.service.impl.VitalSignsServiceImpl;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.VitalSignRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VitalSignsServiceImplTest {

    @Mock
    private MedicalVisitRepository medicalVisitRepository;

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    @Mock
    private VitalSignRepository vitalSignRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private VitalSignsServiceImpl vitalSignsService;

    @Nested
    @DisplayName("MEDICAL_RECORDS_ADD_VITAL_SIGNS")
    class AddVitalSignsTests {

        @Test
        @DisplayName("[Happy Path] Valid vital signs are persisted and returned")
        void addVitalSigns_validRequest_returnsSavedVitalSigns() {
            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(MedicalVisit.builder().medicalVisitId(1L).build()));
            when(vitalSignRepository.save(any(VitalSign.class))).thenAnswer(i -> {
                VitalSign entity = i.getArgument(0);
                entity.setVitalSignId(50L);
                return entity;
            });

            AddVitalSignsRequest req = AddVitalSignsRequest.builder()
                    .examId("1")
                    .machLanPhut(80)
                    .huyetApTamThu(120)
                    .huyetApTamTruong(80)
                    .nhipThoLanPhut(18)
                    .spo2PhanTram(BigDecimal.valueOf(98.5))
                    .build();

            VitalSignsResponse res = vitalSignsService.addVitalSigns(req);

            assertNotNull(res);
            assertEquals(50L, res.getVitalSignId());
            assertEquals(1L, res.getExamId());
            assertEquals(80, res.getMachLanPhut());
            assertEquals(120, res.getHuyetApTamThu());
            assertEquals(80, res.getHuyetApTamTruong());
            verify(vitalSignRepository).save(any(VitalSign.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing exam returns exam-not-found error")
        void addVitalSigns_missingExam_throwsNotFound() {
            when(medicalVisitRepository.findById(99L)).thenReturn(Optional.empty());

            AddVitalSignsRequest req = AddVitalSignsRequest.builder()
                    .examId("99")
                    .build();

            AppException ex = assertThrows(AppException.class, () -> vitalSignsService.addVitalSigns(req));
            assertEquals(ErrorCode.EXAM_NOT_FOUND, ex.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Diastolic pressure not below systolic returns validation error")
        void addVitalSigns_invalidBloodPressure_throwsBadRequest() {
            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(MedicalVisit.builder().medicalVisitId(1L).build()));

            AddVitalSignsRequest req = AddVitalSignsRequest.builder()
                    .examId("1")
                    .huyetApTamThu(110)
                    .huyetApTamTruong(115)
                    .build();

            AppException ex = assertThrows(AppException.class, () -> vitalSignsService.addVitalSigns(req));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, ex.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] SpO2 outside the allowed range returns validation error")
        void addVitalSigns_spo2OutsideRange_throwsBadRequest() {
            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(MedicalVisit.builder().medicalVisitId(1L).build()));

            AddVitalSignsRequest req = AddVitalSignsRequest.builder()
                    .examId("1")
                    .spo2PhanTram(BigDecimal.valueOf(105))
                    .build();

            AppException ex = assertThrows(AppException.class, () -> vitalSignsService.addVitalSigns(req));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, ex.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Abnormality flag without description returns validation error")
        void addVitalSigns_missingAbnormalityDescription_throwsBadRequest() {
            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(MedicalVisit.builder().medicalVisitId(1L).build()));

            AddVitalSignsRequest req = AddVitalSignsRequest.builder()
                    .examId("1")
                    .coBatThuongCoQuan(true)
                    .batThuongCoQuanGhiRo(null)
                    .build();

            AppException ex = assertThrows(AppException.class, () -> vitalSignsService.addVitalSigns(req));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, ex.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_GET_LIST_VITAL_SIGNS")
    class GetListVitalSignsTests {

        @Test
        @DisplayName("[Happy Path] Existing vital signs are returned in chronological order")
        void getListVitalSigns_existingExam_returnsVitalSigns() {
            MedicalVisit visit = MedicalVisit.builder()
                    .medicalVisitId(1L)
                    .medicalRecordId(11L)
                    .build();
            VitalSign vitalSign = VitalSign.builder()
                    .vitalSignId(50L)
                    .medicalVisitId(1L)
                    .pulse(BigDecimal.valueOf(80))
                    .build();
            when(medicalVisitRepository.findById(1L)).thenReturn(Optional.of(visit));
            when(vitalSignRepository.findByMedicalVisitIdOrderByTimestampAsc(1L)).thenReturn(List.of(vitalSign));

            List<VitalSignsResponse> result = vitalSignsService.getListVitalSigns("1");

            assertEquals(1, result.size());
            assertEquals(50L, result.get(0).getVitalSignId());
            assertEquals(80, result.get(0).getMachLanPhut());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing exam identifier returns required-parameter error")
        void getListVitalSigns_missingExamId_throwsBadRequest() {
            AppException ex = assertThrows(AppException.class, () -> vitalSignsService.getListVitalSigns(null));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, ex.getErrorCode());
        }
    }
}
