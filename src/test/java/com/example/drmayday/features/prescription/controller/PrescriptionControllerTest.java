package com.example.drmayday.features.prescription.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.prescription.dto.CreatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionItemResponse;
import com.example.drmayday.features.prescription.dto.PrescriptionResponse;
import com.example.drmayday.features.prescription.dto.StopInstructionResponse;
import com.example.drmayday.features.prescription.dto.StopMedicationResponse;
import com.example.drmayday.features.prescription.dto.UpdatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.UpsertStopMedicationRequest;
import com.example.drmayday.features.prescription.service.PrescriptionService;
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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PrescriptionControllerTest {

    private static final String BASE = "/api/v1/prescriptions";
    private static final String STOP = "/api/v1/stop-instructions";

    private MockMvc mockMvc;

    @Mock
    private PrescriptionService prescriptionService;

    @InjectMocks
    private PrescriptionController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static PrescriptionResponse sampleResponse() {
        return PrescriptionResponse.builder()
                .prescriptionId("100").recordId("1")
                .ngayKeDon(LocalDate.of(2026, 11, 24)).trangThaiDon("DANG_DIEU_TRI").ngungThuocLanSau(false)
                .items(List.of(
                        PrescriptionItemResponse.builder().chiTietId("1").maThuoc("T01").lieuDung("1 viên").thoiGianDung("7 ngày").build(),
                        PrescriptionItemResponse.builder().chiTietId("2").tenThuocBoSung("Thuốc nam").lieuDung("2 viên").thoiGianDung("5 ngày").build()))
                .build();
    }

    private static StopMedicationResponse sampleStopResponse() {
        return StopMedicationResponse.builder()
                .donThuocId("100").ngungThuocLanSau(true)
                .instructions(List.of(StopInstructionResponse.builder()
                        .chiDanId("1").thuocCanNgung("Cetirizin").mucDich("Test kich thich").build()))
                .build();
    }

    // ── PRESCRIPTIONS_CREATE_PRESCRIPTIONS ──

    @Nested
    @DisplayName("PRESCRIPTIONS_CREATE_PRESCRIPTIONS")
    class CreatePrescription {

        @Test
        @DisplayName("[Happy Path] Returns created")
        void createPrescription_returns_created() throws Exception {
            when(prescriptionService.createPrescription(any(CreatePrescriptionRequest.class))).thenReturn(sampleResponse());

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                            {"record_id": 1, "prescribed_date": "2026-11-24",
                             "items": [{"medicine_id": "T01", "dosage": "1 viên", "duration": "7 ngày"},
                                       {"custom_medicine_name": "Thuốc nam", "dosage": "2 viên", "duration": "5 ngày"}]}
                            """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.prescription_id").value("100"))
                    .andExpect(jsonPath("$.data.prescribed_date").value("2026-11-24"))
                    .andExpect(jsonPath("$.data.items.length()").value(2))
                    .andExpect(jsonPath("$.data.items[1].custom_medicine_name").value("Thuốc nam"));

            ArgumentCaptor<CreatePrescriptionRequest> captor = ArgumentCaptor.forClass(CreatePrescriptionRequest.class);
            verify(prescriptionService).createPrescription(captor.capture());
            assertEquals(1L, captor.getValue().getRecordId());
            assertEquals(LocalDate.of(2026, 11, 24), captor.getValue().getNgayKeDon());
            assertEquals("T01", captor.getValue().getItems().get(0).getMaThuoc());
        }

        @Test
        @DisplayName("[Unhappy Path] Empty items")
        void createPrescription_empty_items() throws Exception {
            when(prescriptionService.createPrescription(any())).thenThrow(new AppException(ErrorCode.PRESCRIPTION_ITEMS_EMPTY));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\": 1, \"items\": []}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("8001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Malformed date")
        void createPrescription_malformed_date() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\": 1, \"prescribed_date\": \"24/11/2026\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
            verify(prescriptionService, never()).createPrescription(any());
        }

        @Test
        @DisplayName("[Exception Path] Medical record not found")
        void createPrescription_record_not_found() throws Exception {
            when(prescriptionService.createPrescription(any()))
                    .thenThrow(new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\": 999, \"items\": []}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("4001"));
        }
    }

    // ── PRESCRIPTIONS_GET_PRESCRIPTIONS ──

    @Nested
    @DisplayName("PRESCRIPTIONS_GET_PRESCRIPTIONS")
    class GetPrescriptions {

        @Test
        @DisplayName("[Happy Path] Filters by record")
        void getPrescriptions_filters_by_record() throws Exception {
            when(prescriptionService.getPrescriptions(eq(1L), eq(null), eq(null), eq(null), eq(null), eq(null)))
                    .thenReturn(List.of(sampleResponse()));

            mockMvc.perform(get(BASE).param("record_id", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].prescription_id").value("100"))
                    .andExpect(jsonPath("$.data[0].stop_medication_next_time").value(false));
        }

        @Test
        @DisplayName("[Happy Path] Filters by record with no results")
        void getPrescriptions_filters_by_record_no_results() throws Exception {
            when(prescriptionService.getPrescriptions(eq(1L), eq(null), eq(null), eq(null), eq(null), eq(null)))
                    .thenReturn(List.of());

            mockMvc.perform(get(BASE).param("record_id", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(0));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing filters")
        void getPrescriptions_missing_filters() throws Exception {
            when(prescriptionService.getPrescriptions(eq(null), eq(null), eq(null), eq(null), eq(null), eq(null)))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Cần truyền ít nhất một trong hai tham số"));

            mockMvc.perform(get(BASE))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Non numeric filter")
        void getPrescriptions_non_numeric_filter() throws Exception {
            mockMvc.perform(get(BASE).param("record_id", "abc"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }
    }

    // ── PRESCRIPTIONS_UPDATE_PRESCRIPTION ──

    @Nested
    @DisplayName("PRESCRIPTIONS_UPDATE_PRESCRIPTION")
    class UpdatePrescription {

        @Test
        @DisplayName("[Happy Path] Updates prescription")
        void updatePrescription_updates_prescription() throws Exception {
            PrescriptionResponse updated = sampleResponse();
            updated.setTrangThaiDon("HOAN_THANH");
            when(prescriptionService.updatePrescription(eq(100L), any(UpdatePrescriptionRequest.class))).thenReturn(updated);

            mockMvc.perform(put(BASE + "/100").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"prescription_status\": \"HOAN_THANH\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.prescription_status").value("HOAN_THANH"));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void updatePrescription_prescription_not_found() throws Exception {
            when(prescriptionService.updatePrescription(eq(999L), any()))
                    .thenThrow(new AppException(ErrorCode.PRESCRIPTION_NOT_FOUND));

            mockMvc.perform(put(BASE + "/999").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"prescription_status\":\"HUY\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("8003"));
        }

        @Test
        @DisplayName("[Unhappy Path] Item violates xor")
        void updatePrescription_item_violates_xor() throws Exception {
            when(prescriptionService.updatePrescription(eq(100L), any()))
                    .thenThrow(new AppException(ErrorCode.PRESCRIPTION_ITEM_MEDICATION_CONFLICT));

            mockMvc.perform(put(BASE + "/100").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"items\": [{\"medicine_id\": \"T01\", \"custom_medicine_name\": \"B\"}]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("8004"));
        }
    }

    // ── PRESCRIPTIONS_UPSERT_STOP_MEDICATION ──

    @Nested
    @DisplayName("PRESCRIPTIONS_UPSERT_STOP_MEDICATION")
    class UpsertStopMedication {

        @Test
        @DisplayName("[Happy Path] Saves instructions")
        void upsertStopMedication_saves_instructions() throws Exception {
            when(prescriptionService.upsertStopMedication(any(UpsertStopMedicationRequest.class))).thenReturn(sampleStopResponse());

            mockMvc.perform(put(STOP).contentType(MediaType.APPLICATION_JSON).content("""
                            {"prescription_id": 100,
                             "instructions": [{"medication_to_stop": "Cetirizin", "purpose": "Test kich thich"}]}
                            """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.prescription_id").value("100"))
                    .andExpect(jsonPath("$.data.stop_medication_next_time").value(true))
                    .andExpect(jsonPath("$.data.instructions[0].stop_instruction_id").value("1"));

            verify(prescriptionService, never()).updatePrescription(any(), any());
        }

        @Test
        @DisplayName("[Unhappy Path] Other purpose without description")
        void upsertStopMedication_other_purpose_without_description() throws Exception {
            when(prescriptionService.upsertStopMedication(any()))
                    .thenThrow(new AppException(ErrorCode.STOP_PURPOSE_OTHER_DESCRIPTION_REQUIRED));

            mockMvc.perform(put(STOP).contentType(MediaType.APPLICATION_JSON).content(
                            "{\"prescription_id\": 100, \"instructions\": [{\"medication_to_stop\": \"A\", \"purpose\": \"Khac\"}]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("8201"));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void upsertStopMedication_prescription_not_found() throws Exception {
            when(prescriptionService.upsertStopMedication(any()))
                    .thenThrow(new AppException(ErrorCode.PRESCRIPTION_NOT_FOUND));

            mockMvc.perform(put(STOP).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"prescription_id\": 999, \"instructions\": []}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("8003"));
        }
    }

    // ── PRESCRIPTIONS_GET_STOP_MEDICATION ──

    @Nested
    @DisplayName("PRESCRIPTIONS_GET_STOP_MEDICATION")
    class GetStopMedication {

        @Test
        @DisplayName("[Happy Path] Returns instructions")
        void getStopMedication_returns_instructions() throws Exception {
            when(prescriptionService.getStopMedication(100L)).thenReturn(sampleStopResponse());

            mockMvc.perform(get(STOP).param("prescription_id", "100"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.instructions.length()").value(1));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing prescription id")
        void getStopMedication_missing_prescription_id() throws Exception {
            when(prescriptionService.getStopMedication(null))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: prescription_id"));

            mockMvc.perform(get(STOP))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc: prescription_id"));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void getStopMedication_prescription_not_found() throws Exception {
            when(prescriptionService.getStopMedication(999L)).thenThrow(new AppException(ErrorCode.PRESCRIPTION_NOT_FOUND));

            mockMvc.perform(get(STOP).param("prescription_id", "999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("8003"));
        }
    }
}
