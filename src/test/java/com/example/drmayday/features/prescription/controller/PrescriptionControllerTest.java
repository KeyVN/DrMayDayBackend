package com.example.drmayday.features.prescription.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.prescription.dto.CreatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionItemResponse;
import com.example.drmayday.features.prescription.dto.PrescriptionResponse;
import com.example.drmayday.features.prescription.dto.SlidePrescriptionItemResponse;
import com.example.drmayday.features.prescription.dto.SlidePrescriptionRecordResponse;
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
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
    private static final String STOP = BASE + "/stop-instructions";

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
                .prescriptionId("100").recordId("1").phienKhamId("10")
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
                            {"record_id": "1", "phien_kham_id": 10, "ngay_ke_don": "2026-11-24",
                             "items": [{"ma_thuoc": "T01", "lieu_dung": "1 viên", "thoi_gian_dung": "7 ngày"},
                                       {"ten_thuoc_bo_sung": "Thuốc nam", "lieu_dung": "2 viên", "thoi_gian_dung": "5 ngày"}]}
                            """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.prescription_id").value("100"))
                    .andExpect(jsonPath("$.data.ngay_ke_don").value("2026-11-24"))
                    .andExpect(jsonPath("$.data.items.length()").value(2))
                    .andExpect(jsonPath("$.data.items[1].ten_thuoc_bo_sung").value("Thuốc nam"));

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
                            .content("{\"record_id\": 1, \"phien_kham_id\": 10, \"items\": []}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("8001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Malformed date")
        void createPrescription_malformed_date() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\": 1, \"phien_kham_id\": 10, \"ngay_ke_don\": \"24/11/2026\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
            verify(prescriptionService, never()).createPrescription(any());
        }

        @Test
        @DisplayName("[Exception Path] Visit not in record")
        void createPrescription_visit_not_in_record() throws Exception {
            when(prescriptionService.createPrescription(any())).thenThrow(new AppException(ErrorCode.EXAM_NOT_FOUND));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\": 1, \"phien_kham_id\": 99, \"items\": []}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("5008"));
        }
    }

    // ── PRESCRIPTIONS_GET_PRESCRIPTIONS ──

    @Nested
    @DisplayName("PRESCRIPTIONS_GET_PRESCRIPTIONS")
    class GetPrescriptions {

        @Test
        @DisplayName("[Happy Path] Filters by visit")
        void getPrescriptions_filters_by_visit() throws Exception {
            when(prescriptionService.getPrescriptions(10L, null)).thenReturn(List.of(sampleResponse()));

            mockMvc.perform(get(BASE).param("phien_kham_id", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].prescription_id").value("100"))
                    .andExpect(jsonPath("$.data[0].ngung_thuoc_lan_sau").value(false));
        }

        @Test
        @DisplayName("[Happy Path] Filters by record")
        void getPrescriptions_filters_by_record() throws Exception {
            when(prescriptionService.getPrescriptions(null, 1L)).thenReturn(List.of());

            mockMvc.perform(get(BASE).param("record_id", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(0));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing filters")
        void getPrescriptions_missing_filters() throws Exception {
            when(prescriptionService.getPrescriptions(null, null))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Cần truyền ít nhất một trong hai tham số"));

            mockMvc.perform(get(BASE))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Non numeric filter")
        void getPrescriptions_non_numeric_filter() throws Exception {
            mockMvc.perform(get(BASE).param("phien_kham_id", "abc"))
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
                            .content("{\"trang_thai_don\": \"HOAN_THANH\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.trang_thai_don").value("HOAN_THANH"));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void updatePrescription_prescription_not_found() throws Exception {
            when(prescriptionService.updatePrescription(eq(999L), any()))
                    .thenThrow(new AppException(ErrorCode.PRESCRIPTION_NOT_FOUND));

            mockMvc.perform(put(BASE + "/999").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("8003"));
        }

        @Test
        @DisplayName("[Unhappy Path] Item violates xor")
        void updatePrescription_item_violates_xor() throws Exception {
            when(prescriptionService.updatePrescription(eq(100L), any()))
                    .thenThrow(new AppException(ErrorCode.PRESCRIPTION_ITEM_MEDICATION_CONFLICT));

            mockMvc.perform(put(BASE + "/100").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"items\": [{\"ma_thuoc\": \"T01\", \"ten_thuoc_bo_sung\": \"B\"}]}"))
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
                            {"don_thuoc_id": 100,
                             "instructions": [{"thuoc_can_ngung": "Cetirizin", "muc_dich": "Test kich thich"}]}
                            """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.don_thuoc_id").value("100"))
                    .andExpect(jsonPath("$.data.ngung_thuoc_lan_sau").value(true))
                    .andExpect(jsonPath("$.data.instructions[0].chi_dan_id").value("1"));

            verify(prescriptionService, never()).updatePrescription(any(), any());
        }

        @Test
        @DisplayName("[Unhappy Path] Other purpose without description")
        void upsertStopMedication_other_purpose_without_description() throws Exception {
            when(prescriptionService.upsertStopMedication(any()))
                    .thenThrow(new AppException(ErrorCode.STOP_PURPOSE_OTHER_DESCRIPTION_REQUIRED));

            mockMvc.perform(put(STOP).contentType(MediaType.APPLICATION_JSON).content(
                            "{\"don_thuoc_id\": 100, \"instructions\": [{\"thuoc_can_ngung\": \"A\", \"muc_dich\": \"Khac\"}]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("8201"));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void upsertStopMedication_prescription_not_found() throws Exception {
            when(prescriptionService.upsertStopMedication(any()))
                    .thenThrow(new AppException(ErrorCode.PRESCRIPTION_NOT_FOUND));

            mockMvc.perform(put(STOP).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"don_thuoc_id\": 999, \"instructions\": []}"))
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

            mockMvc.perform(get(STOP).param("don_thuoc_id", "100"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.instructions.length()").value(1));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing prescription id")
        void getStopMedication_missing_prescription_id() throws Exception {
            when(prescriptionService.getStopMedication(null))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: don_thuoc_id"));

            mockMvc.perform(get(STOP))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc: don_thuoc_id"));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void getStopMedication_prescription_not_found() throws Exception {
            when(prescriptionService.getStopMedication(999L)).thenThrow(new AppException(ErrorCode.PRESCRIPTION_NOT_FOUND));

            mockMvc.perform(get(STOP).param("don_thuoc_id", "999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("8003"));
        }
    }

    // ── SLIDE_RX01_AND_GET_BY_MEDICAL_RECORD ──

    @Nested
    @DisplayName("SLIDE_PRESCRIPTION_COMPAT")
    class SlidePrescriptionCompat {

        private MockMvc strictMockMvc() {
            JsonMapper strictMapper = JsonMapper.builder()
                    .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .build();
            return MockMvcBuilders.standaloneSetup(controller)
                    .setControllerAdvice(new GlobalExceptionHandler())
                    .setMessageConverters(new JacksonJsonHttpMessageConverter(strictMapper))
                    .build();
        }

        private SlidePrescriptionRecordResponse sampleSlideResponse() {
            return SlidePrescriptionRecordResponse.builder()
                    .id("10")
                    .medicalRecordId("2")
                    .note("Uống thuốc đúng giờ, tái khám sau 7 ngày")
                    .createdAt(OffsetDateTime.parse("2026-12-01T04:30:00Z"))
                    .items(List.of(
                            SlidePrescriptionItemResponse.builder()
                                    .id("1")
                                    .medicineName("Bilastine 20mg")
                                    .dosage("1 viên")
                                    .frequency("1 lần/ngày")
                                    .duration("14 ngày")
                                    .instruction("Uống trước ăn 1 giờ")
                                    .build(),
                            SlidePrescriptionItemResponse.builder()
                                    .id("2")
                                    .medicineName("Cetirizine 10mg")
                                    .dosage("1 viên")
                                    .frequency("1 lần/tối")
                                    .duration("7 ngày")
                                    .instruction(null)
                                    .build()))
                    .build();
        }

        @Test
        @DisplayName("[Happy Path] POST /api/v1/prescriptions routes Slide payload to createSlidePrescription under strict Jackson 3")
        void createSlidePrescription_mobilePayload_returns201AndPassesStrictJackson3() throws Exception {
            when(prescriptionService.createSlidePrescription(any(CreatePrescriptionRequest.class)))
                    .thenReturn(sampleSlideResponse());

            MockMvc strict = strictMockMvc();
            strict.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "2",
                                      "note": "Uống thuốc đúng giờ, tái khám sau 7 ngày",
                                      "items": [
                                        {
                                          "medicine_name": "Bilastine 20mg",
                                          "dosage": "1 viên",
                                          "frequency": "1 lần/ngày",
                                          "duration": "14 ngày",
                                          "instruction": "Uống trước ăn 1 giờ"
                                        },
                                        {
                                          "medicine_name": "Cetirizine 10mg",
                                          "dosage": "1 viên",
                                          "frequency": "1 lần/tối",
                                          "duration": "7 ngày",
                                          "instruction": null
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.message").value("Kê đơn thuốc thành công"))
                    .andExpect(jsonPath("$.data.id").value("10"))
                    .andExpect(jsonPath("$.data.medical_record_id").value("2"))
                    .andExpect(jsonPath("$.data.note").value("Uống thuốc đúng giờ, tái khám sau 7 ngày"))
                    .andExpect(jsonPath("$.data.created_at").value("2026-12-01T04:30:00Z"))
                    .andExpect(jsonPath("$.data.items.length()").value(2))
                    .andExpect(jsonPath("$.data.items[0].id").value("1"))
                    .andExpect(jsonPath("$.data.items[0].medicine_name").value("Bilastine 20mg"))
                    .andExpect(jsonPath("$.data.items[0].dosage").value("1 viên"))
                    .andExpect(jsonPath("$.data.items[0].frequency").value("1 lần/ngày"))
                    .andExpect(jsonPath("$.data.items[0].duration").value("14 ngày"))
                    .andExpect(jsonPath("$.data.items[0].instruction").value("Uống trước ăn 1 giờ"))
                    .andExpect(jsonPath("$.data.items[1].instruction").value(nullValue()));

            ArgumentCaptor<CreatePrescriptionRequest> captor = ArgumentCaptor.forClass(CreatePrescriptionRequest.class);
            verify(prescriptionService).createSlidePrescription(captor.capture());
            verify(prescriptionService, never()).createPrescription(any());
            assertEquals("2", captor.getValue().getMedicalRecordId());
            assertEquals("Bilastine 20mg", captor.getValue().getItems().get(0).getMedicineName());

            // Unknown properties must still be rejected by strict Jackson 3
            strict.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"medical_record_id\":\"2\",\"unexpected_field\":true,\"items\":[]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));

            // Legacy payload must still route to legacy createPrescription under strict Jackson 3
            when(prescriptionService.createPrescription(any(CreatePrescriptionRequest.class)))
                    .thenReturn(sampleResponse());
            strict.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "record_id": 1,
                                      "phien_kham_id": 10,
                                      "ngay_ke_don": "2026-11-24",
                                      "trang_thai_don": "DANG_DIEU_TRI",
                                      "ghi_chu_dieu_tri": "Ghi chú",
                                      "items": [
                                        {
                                          "ma_thuoc": "T01",
                                          "lieu_dung": "1 viên",
                                          "thoi_gian_dung": "7 ngày",
                                          "ma_ke_hoach_dieu_tri": "KH01"
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.prescription_id").value("100"));
            verify(prescriptionService).createPrescription(any(CreatePrescriptionRequest.class));

            PreAuthorize preAuthorize = PrescriptionController.class
                    .getMethod("createPrescription", CreatePrescriptionRequest.class)
                    .getAnnotation(PreAuthorize.class);
            assertNotNull(preAuthorize);
            assertEquals("hasAnyRole('ADMIN','BAC_SI','DOCTOR')", preAuthorize.value());
        }

        @Test
        @DisplayName("[Unhappy Path] POST Slide errors map to 9994, 1009, 1010, and 8001")
        void createSlidePrescription_errorResponses_mapExpectedCodes() throws Exception {
            when(prescriptionService.createSlidePrescription(any()))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND))
                    .thenThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN))
                    .thenThrow(new AppException(ErrorCode.SLIDE_CONFLICT))
                    .thenThrow(new AppException(ErrorCode.PRESCRIPTION_ITEMS_EMPTY));

            String payload = "{\"medical_record_id\":\"2\",\"items\":[]}";

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));

            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("8001"));
        }

        @Test
        @DisplayName("[Happy Path] GET /api/v1/prescriptions/medical-record/{id} returns SlidePrescriptionRecordResponse[]")
        void getSlidePrescriptionsByMedicalRecord_returnsSlideArray() throws Exception {
            when(prescriptionService.getSlidePrescriptionsByMedicalRecord("2"))
                    .thenReturn(List.of(sampleSlideResponse()));

            mockMvc.perform(get(BASE + "/medical-record/2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].id").value("10"))
                    .andExpect(jsonPath("$.data[0].medical_record_id").value("2"))
                    .andExpect(jsonPath("$.data[0].created_at").value("2026-12-01T04:30:00Z"))
                    .andExpect(jsonPath("$.data[0].items[0].medicine_name").value("Bilastine 20mg"));

            PreAuthorize preAuthorize = PrescriptionController.class
                    .getMethod("getPrescriptionsByMedicalRecord", String.class)
                    .getAnnotation(PreAuthorize.class);
            assertNotNull(preAuthorize);
            assertEquals("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')", preAuthorize.value());
        }

        @Test
        @DisplayName("[Unhappy Path] GET /api/v1/prescriptions/medical-record/{id} returns 1009 and 9994")
        void getSlidePrescriptionsByMedicalRecord_errorResponses_mapExpectedCodes() throws Exception {
            when(prescriptionService.getSlidePrescriptionsByMedicalRecord("2"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN));
            mockMvc.perform(get(BASE + "/medical-record/2"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            when(prescriptionService.getSlidePrescriptionsByMedicalRecord("999"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));
            mockMvc.perform(get(BASE + "/medical-record/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }

        @Test
        @DisplayName("[Alternate Path] Accepts English query and DTO aliases alongside Vietnamese fields")
        void englishAliases_workAlongsideVietnameseFields() throws Exception {
            when(prescriptionService.createPrescription(any(CreatePrescriptionRequest.class))).thenReturn(sampleResponse());
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                            {"record_id": 1, "exam_id": 10, "prescribed_date": "2026-11-24",
                             "prescription_status": "DANG_DIEU_TRI", "treatment_notes": "Uống sau ăn",
                             "items": [{"medicine_id": "T01", "treatment_plan_id": "KH1"}]}
                            """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));

            ArgumentCaptor<CreatePrescriptionRequest> captor = ArgumentCaptor.forClass(CreatePrescriptionRequest.class);
            verify(prescriptionService).createPrescription(captor.capture());
            assertEquals(10L, captor.getValue().getPhienKhamId());
            assertEquals("Uống sau ăn", captor.getValue().getGhiChuDieuTri());
            assertEquals("T01", captor.getValue().getItems().get(0).getMaThuoc());

            when(prescriptionService.getPrescriptions(10L, 1L)).thenReturn(List.of(sampleResponse()));
            mockMvc.perform(get(BASE).param("exam_id", "10").param("record_id", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(1));

            when(prescriptionService.getStopMedication(100L)).thenReturn(sampleStopResponse());
            mockMvc.perform(get(STOP).param("prescription_id", "100"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.don_thuoc_id").value("100"));
        }
    }
}
