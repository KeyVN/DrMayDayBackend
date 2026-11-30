package com.example.drmayday.features.prescription.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.entity.Medication;
import com.example.drmayday.entity.MedicationDiscontinuation;
import com.example.drmayday.entity.Prescription;
import com.example.drmayday.entity.PrescriptionItem;
import com.example.drmayday.features.prescription.dto.CreatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionItemRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionResponse;
import com.example.drmayday.features.prescription.dto.StopInstructionRequest;
import com.example.drmayday.features.prescription.dto.StopMedicationResponse;
import com.example.drmayday.features.prescription.dto.UpdatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.UpsertStopMedicationRequest;
import com.example.drmayday.features.prescription.service.impl.PrescriptionServiceImpl;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import com.example.drmayday.repository.MedicationDiscontinuationRepository;
import com.example.drmayday.repository.MedicationRepository;
import com.example.drmayday.repository.PrescriptionItemRepository;
import com.example.drmayday.repository.PrescriptionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PrescriptionServiceImplTest {

    private static final long RECORD_ID = 1L;
    private static final long OTHER_RECORD_ID = 2L;
    private static final long VISIT_ID = 10L;
    private static final long PRESCRIPTION_ID = 100L;
    private static final long PATIENT_ID = 5L;

    @Mock private PrescriptionRepository prescriptionRepository;
    @Mock private PrescriptionItemRepository prescriptionItemRepository;
    @Mock private MedicationRepository medicationRepository;
    @Mock private MedicationDiscontinuationRepository discontinuationRepository;
    @Mock private MedicalRecordRepository medicalRecordRepository;
    @Mock private MedicalVisitRepository medicalVisitRepository;

    @InjectMocks private PrescriptionServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ── Fixtures ──

    private static MedicalRecord record(long id, long patientId) {
        return MedicalRecord.builder().medicalRecordId(id).patientId(patientId).medicalRecordType("CAP").build();
    }

    private static MedicalVisit visit(long id, long recordId) {
        return MedicalVisit.builder().medicalVisitId(id).medicalRecordId(recordId).medicalRecordType("CAP").build();
    }

    private static Prescription prescription() {
        return Prescription.builder()
                .prescriptionId(PRESCRIPTION_ID)
                .medicalRecordId(RECORD_ID)
                .medicalVisitId(VISIT_ID)
                .prescriptionDate(LocalDate.of(2026, 11, 20))
                .prescriptionStatus("DANG_DIEU_TRI")
                .stopMedicationAtNextVisit(false)
                .build();
    }

    private static PrescriptionItemRequest catalogItem(String medicationId) {
        return PrescriptionItemRequest.builder().maThuoc(medicationId).lieuDung("1 viên/ngày").thoiGianDung("7 ngày").build();
    }

    private static PrescriptionItemRequest freeTextItem(String name) {
        return PrescriptionItemRequest.builder().tenThuocBoSung(name).lieuDung("2 viên/ngày").thoiGianDung("5 ngày").build();
    }

    private static CreatePrescriptionRequest createRequest(List<PrescriptionItemRequest> items) {
        return CreatePrescriptionRequest.builder().recordId(RECORD_ID).phienKhamId(VISIT_ID).items(items).build();
    }

    private static StopInstructionRequest stopRow(String medication, String purpose, String otherDescription) {
        return StopInstructionRequest.builder()
                .thuocCanNgung(medication).thoiGianNgungNgay(3).mucDich(purpose).mucDichKhacGhiRo(otherDescription).build();
    }

    private void givenRecordAndVisit() {
        when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));
        when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit(VISIT_ID, RECORD_ID)));
    }

    private void givenCatalog(String... medicationIds) {
        List<Medication> found = new ArrayList<>();
        for (String id : medicationIds) {
            found.add(Medication.builder().medicationId(id).medicationName(id).build());
        }
        when(medicationRepository.findAllById(anyIterable())).thenReturn(found);
    }

    /** Assigns ids to saved rows like the IDENTITY column would. */
    private void givenSavesAssignIds() {
        when(prescriptionRepository.save(any(Prescription.class))).thenAnswer(inv -> {
            Prescription p = inv.getArgument(0);
            if (p.getPrescriptionId() == null) {
                p.setPrescriptionId(PRESCRIPTION_ID);
            }
            return p;
        });
        givenItemSavesAssignIds();
    }

    private void givenItemSavesAssignIds() {
        AtomicLong nextId = new AtomicLong(1000);
        when(prescriptionItemRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<PrescriptionItem> items = inv.getArgument(0);
            items.forEach(i -> i.setPrescriptionItemId(nextId.getAndIncrement()));
            return items;
        });
    }

    private void loginAsPatient(long patientId) {
        UserPrincipal principal = UserPrincipal.create(patientId, "0912345678", "benh_nhan");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static void assertError(ErrorCode expected, Executable call) {
        AppException ex = assertThrows(AppException.class, call);
        assertEquals(expected, ex.getErrorCode());
    }

    /** Also checks the specific message, which tells the frontend which field is wrong. */
    private static void assertError(ErrorCode expected, String message, Executable call) {
        AppException ex = assertThrows(AppException.class, call);
        assertEquals(expected, ex.getErrorCode());
        assertEquals(message, ex.getMessage());
    }

    // ── PRESCRIPTIONS_CREATE_PRESCRIPTIONS ──

    @Nested
    @DisplayName("PRESCRIPTIONS_CREATE_PRESCRIPTIONS")
    class CreatePrescription {

        @Test
        @DisplayName("[Happy Path] Creates prescription with defaults")
        void createPrescription_creates_prescription_with_defaults() {
            givenRecordAndVisit();
            givenCatalog("T01");
            givenSavesAssignIds();

            PrescriptionResponse res = service.createPrescription(
                    createRequest(List.of(catalogItem("T01"), freeTextItem("Thuốc nam"))));

            assertEquals(String.valueOf(PRESCRIPTION_ID), res.getPrescriptionId());
            assertEquals(String.valueOf(RECORD_ID), res.getRecordId());
            assertEquals(String.valueOf(VISIT_ID), res.getPhienKhamId());
            assertEquals("DANG_DIEU_TRI", res.getTrangThaiDon());
            assertEquals(LocalDate.now(), res.getNgayKeDon());
            assertFalse(res.getNgungThuocLanSau());
            assertEquals(2, res.getItems().size());
            assertEquals("T01", res.getItems().get(0).getMaThuoc());
            assertEquals("Thuốc nam", res.getItems().get(1).getTenThuocBoSung());
            assertEquals("1000", res.getItems().get(0).getChiTietId());
        }

        @Test
        @DisplayName("[Alternate Path] Keeps explicit header fields")
        void createPrescription_keeps_explicit_header_fields() {
            givenRecordAndVisit();
            givenSavesAssignIds();
            CreatePrescriptionRequest req = createRequest(List.of(freeTextItem("Thuốc nam")));
            req.setNgayKeDon(LocalDate.of(2026, 1, 15));
            req.setTrangThaiDon("HOAN_THANH");
            req.setGhiChuDieuTri("Uống sau ăn");

            PrescriptionResponse res = service.createPrescription(req);

            assertEquals(LocalDate.of(2026, 1, 15), res.getNgayKeDon());
            assertEquals("HOAN_THANH", res.getTrangThaiDon());
            assertEquals("Uống sau ăn", res.getGhiChuDieuTri());
            verify(medicationRepository, never()).findAllById(anyIterable());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing record id")
        void createPrescription_missing_record_id() {
            CreatePrescriptionRequest req = createRequest(List.of(freeTextItem("A")));
            req.setRecordId(null);

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: record_id",
                    () -> service.createPrescription(req));
            verify(medicalRecordRepository, never()).findById(any());
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing visit id")
        void createPrescription_missing_visit_id() {
            CreatePrescriptionRequest req = createRequest(List.of(freeTextItem("A")));
            req.setPhienKhamId(null);

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: phien_kham_id",
                    () -> service.createPrescription(req));
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Empty body")
        void createPrescription_empty_body() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: record_id",
                    () -> service.createPrescription(new CreatePrescriptionRequest()));
        }

        @Test
        @DisplayName("[Unhappy Path] Null request")
        void createPrescription_null_request() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu nội dung đơn thuốc",
                    () -> service.createPrescription(null));
        }

        @Test
        @DisplayName("[Exception Path] Record not found")
        void createPrescription_record_not_found() {
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.MEDICAL_RECORD_NOT_FOUND,
                    () -> service.createPrescription(createRequest(List.of(freeTextItem("A")))));
        }

        @Test
        @DisplayName("[Exception Path] Visit belongs to another record")
        void createPrescription_visit_belongs_to_another_record() {
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit(VISIT_ID, OTHER_RECORD_ID)));

            assertError(ErrorCode.EXAM_NOT_FOUND,
                    () -> service.createPrescription(createRequest(List.of(freeTextItem("A")))));
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Exception Path] Visit not found")
        void createPrescription_visit_not_found() {
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.EXAM_NOT_FOUND,
                    () -> service.createPrescription(createRequest(List.of(freeTextItem("A")))));
        }

        @Test
        @DisplayName("[Unhappy Path] Empty items")
        void createPrescription_empty_items() {
            givenRecordAndVisit();

            assertError(ErrorCode.PRESCRIPTION_ITEMS_EMPTY, () -> service.createPrescription(createRequest(List.of())));
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Null items")
        void createPrescription_null_items() {
            givenRecordAndVisit();

            assertError(ErrorCode.PRESCRIPTION_ITEMS_EMPTY, () -> service.createPrescription(createRequest(null)));
        }

        @Test
        @DisplayName("[Unhappy Path] Item has both medication fields")
        void createPrescription_item_has_both_medication_fields() {
            givenRecordAndVisit();
            PrescriptionItemRequest item = catalogItem("T01");
            item.setTenThuocBoSung("Thuốc nam");

            assertError(ErrorCode.PRESCRIPTION_ITEM_MEDICATION_CONFLICT,
                    () -> service.createPrescription(createRequest(List.of(item))));
        }

        @Test
        @DisplayName("[Unhappy Path] Item has no medication field")
        void createPrescription_item_has_no_medication_field() {
            givenRecordAndVisit();
            PrescriptionItemRequest item = PrescriptionItemRequest.builder().lieuDung("1").thoiGianDung("1").build();

            assertError(ErrorCode.PRESCRIPTION_ITEM_MEDICATION_CONFLICT,
                    () -> service.createPrescription(createRequest(List.of(item))));
        }

        @Test
        @DisplayName("[Unhappy Path] Medication not in catalog")
        void createPrescription_medication_not_in_catalog() {
            givenRecordAndVisit();
            givenCatalog("T01");

            AppException ex = assertThrows(AppException.class, () -> service.createPrescription(
                    createRequest(List.of(catalogItem("T01"), catalogItem("KHONG_CO")))));

            assertEquals(ErrorCode.MEDICATION_NOT_FOUND, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("KHONG_CO"));
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid status")
        void createPrescription_invalid_status() {
            givenRecordAndVisit();
            CreatePrescriptionRequest req = createRequest(List.of(freeTextItem("A")));
            req.setTrangThaiDon("active");

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPrescription(req));
        }

        @Test
        @DisplayName("[Unhappy Path] Item missing dosage")
        void createPrescription_item_missing_dosage() {
            givenRecordAndVisit();
            PrescriptionItemRequest item = freeTextItem("A");
            item.setLieuDung(" ");

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thuốc thứ 1: lieu_dung là bắt buộc",
                    () -> service.createPrescription(createRequest(List.of(item))));
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Item missing duration")
        void createPrescription_item_missing_duration() {
            givenRecordAndVisit();
            PrescriptionItemRequest item = freeTextItem("B");
            item.setThoiGianDung(null);

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thuốc thứ 2: thoi_gian_dung là bắt buộc",
                    () -> service.createPrescription(createRequest(List.of(freeTextItem("A"), item))));
            verify(prescriptionRepository, never()).save(any());
            verify(prescriptionItemRepository, never()).saveAll(anyList());
        }

        @Test
        @DisplayName("[Unhappy Path] Blank additional name")
        void createPrescription_blank_additional_name() {
            givenRecordAndVisit();

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createPrescription(createRequest(List.of(freeTextItem("   ")))));
        }

        @Test
        @DisplayName("[Unhappy Path] Dosage too long")
        void createPrescription_dosage_too_long() {
            givenRecordAndVisit();
            PrescriptionItemRequest item = freeTextItem("A");
            item.setLieuDung("x".repeat(101));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createPrescription(createRequest(List.of(item))));
        }
    }

    // ── PRESCRIPTIONS_GET_PRESCRIPTIONS ──

    @Nested
    @DisplayName("PRESCRIPTIONS_GET_PRESCRIPTIONS")
    class GetPrescriptions {

        @Test
        @DisplayName("[Happy Path] Filters by visit")
        void getPrescriptions_filters_by_visit() {
            Prescription first = prescription();
            Prescription second = prescription();
            second.setPrescriptionId(101L);
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit(VISIT_ID, RECORD_ID)));
            when(prescriptionRepository.findFiltered(VISIT_ID, null)).thenReturn(List.of(first, second));
            when(prescriptionItemRepository.findByPrescriptionIdInOrderByPrescriptionItemIdAsc(anyCollection()))
                    .thenReturn(List.of(
                            PrescriptionItem.builder().prescriptionItemId(1L).prescriptionId(PRESCRIPTION_ID).medicationId("T01").build(),
                            PrescriptionItem.builder().prescriptionItemId(2L).prescriptionId(PRESCRIPTION_ID).additionalMedicationName("B").build()));

            List<PrescriptionResponse> res = service.getPrescriptions(VISIT_ID, null);

            assertEquals(2, res.size());
            assertEquals(2, res.get(0).getItems().size());
            assertTrue(res.get(1).getItems().isEmpty());
        }

        @Test
        @DisplayName("[Happy Path] Filters by record")
        void getPrescriptions_filters_by_record() {
            when(prescriptionRepository.findFiltered(null, RECORD_ID)).thenReturn(List.of(prescription()));
            when(prescriptionItemRepository.findByPrescriptionIdInOrderByPrescriptionItemIdAsc(anyCollection()))
                    .thenReturn(List.of());

            List<PrescriptionResponse> res = service.getPrescriptions(null, RECORD_ID);

            assertEquals(1, res.size());
            assertEquals(String.valueOf(RECORD_ID), res.get(0).getRecordId());
        }

        @Test
        @DisplayName("[Alternate Path] No prescriptions")
        void getPrescriptions_no_prescriptions() {
            when(prescriptionRepository.findFiltered(null, RECORD_ID)).thenReturn(List.of());

            assertTrue(service.getPrescriptions(null, RECORD_ID).isEmpty());
            verify(prescriptionItemRepository, never()).findByPrescriptionIdInOrderByPrescriptionItemIdAsc(anyCollection());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing both filters")
        void getPrescriptions_missing_both_filters() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.getPrescriptions(null, null));
        }

        @Test
        @DisplayName("[Alternate Path] Patient reads own record")
        void getPrescriptions_patient_reads_own_record() {
            loginAsPatient(PATIENT_ID);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));
            when(prescriptionRepository.findFiltered(null, RECORD_ID)).thenReturn(List.of());

            assertTrue(service.getPrescriptions(null, RECORD_ID).isEmpty());
        }

        @Test
        @DisplayName("[Exception Path] Patient reads another patients record")
        void getPrescriptions_patient_reads_another_patients_record() {
            loginAsPatient(99L);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getPrescriptions(null, RECORD_ID));
            verify(prescriptionRepository, never()).findFiltered(any(), any());
        }

        @Test
        @DisplayName("[Exception Path] Patient reads another patients visit")
        void getPrescriptions_patient_reads_another_patients_visit() {
            loginAsPatient(99L);
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit(VISIT_ID, RECORD_ID)));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getPrescriptions(VISIT_ID, null));
        }
    }

    // ── PRESCRIPTIONS_UPDATE_PRESCRIPTION ──

    @Nested
    @DisplayName("PRESCRIPTIONS_UPDATE_PRESCRIPTION")
    class UpdatePrescription {

        @Test
        @DisplayName("[Happy Path] Updates status only")
        void updatePrescription_updates_status_only() {
            Prescription existing = prescription();
            existing.setTreatmentNotes("Ghi chú cũ");
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(existing));
            when(prescriptionRepository.save(any(Prescription.class))).thenAnswer(inv -> inv.getArgument(0));
            when(prescriptionItemRepository.findByPrescriptionIdOrderByPrescriptionItemIdAsc(PRESCRIPTION_ID))
                    .thenReturn(List.of(PrescriptionItem.builder().prescriptionItemId(1L).prescriptionId(PRESCRIPTION_ID).medicationId("T01").build()));

            PrescriptionResponse res = service.updatePrescription(PRESCRIPTION_ID,
                    UpdatePrescriptionRequest.builder().trangThaiDon("HOAN_THANH").build());

            assertEquals("HOAN_THANH", res.getTrangThaiDon());
            assertEquals("Ghi chú cũ", res.getGhiChuDieuTri());
            assertEquals(1, res.getItems().size());
            verify(prescriptionItemRepository, never()).deleteByPrescriptionId(any());
        }

        @Test
        @DisplayName("[Happy Path] Replaces items")
        void updatePrescription_replaces_items() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            when(prescriptionRepository.save(any(Prescription.class))).thenAnswer(inv -> inv.getArgument(0));
            givenCatalog("T01");
            givenItemSavesAssignIds();

            PrescriptionResponse res = service.updatePrescription(PRESCRIPTION_ID, UpdatePrescriptionRequest.builder()
                    .ghiChuDieuTri("Ghi chú mới")
                    .items(List.of(catalogItem("T01"), freeTextItem("B"), freeTextItem("C")))
                    .build());

            assertEquals(3, res.getItems().size());
            assertEquals("Ghi chú mới", res.getGhiChuDieuTri());
            verify(prescriptionItemRepository).deleteByPrescriptionId(PRESCRIPTION_ID);
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<PrescriptionItem>> saved = ArgumentCaptor.forClass(List.class);
            verify(prescriptionItemRepository).saveAll(saved.capture());
            assertTrue(saved.getValue().stream().allMatch(i -> i.getPrescriptionId() == PRESCRIPTION_ID));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void updatePrescription_prescription_not_found() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.PRESCRIPTION_NOT_FOUND, () -> service.updatePrescription(PRESCRIPTION_ID,
                    UpdatePrescriptionRequest.builder().trangThaiDon("HUY").build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Item violates xor")
        void updatePrescription_item_violates_xor() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            PrescriptionItemRequest item = catalogItem("T01");
            item.setTenThuocBoSung("B");

            assertError(ErrorCode.PRESCRIPTION_ITEM_MEDICATION_CONFLICT, () -> service.updatePrescription(
                    PRESCRIPTION_ID, UpdatePrescriptionRequest.builder().items(List.of(item)).build()));
            verify(prescriptionItemRepository, never()).deleteByPrescriptionId(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Item missing dosage")
        void updatePrescription_item_missing_dosage() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            PrescriptionItemRequest item = freeTextItem("A");
            item.setLieuDung(null);

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thuốc thứ 1: lieu_dung là bắt buộc",
                    () -> service.updatePrescription(
                            PRESCRIPTION_ID, UpdatePrescriptionRequest.builder().items(List.of(item)).build()));
            verify(prescriptionItemRepository, never()).deleteByPrescriptionId(any());
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Empty items")
        void updatePrescription_empty_items() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));

            assertError(ErrorCode.PRESCRIPTION_ITEMS_EMPTY, () -> service.updatePrescription(
                    PRESCRIPTION_ID, UpdatePrescriptionRequest.builder().items(List.of()).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid status")
        void updatePrescription_invalid_status() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.updatePrescription(
                    PRESCRIPTION_ID, UpdatePrescriptionRequest.builder().trangThaiDon("Hoan thanh").build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Medication not in catalog")
        void updatePrescription_medication_not_in_catalog() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            givenCatalog();

            assertError(ErrorCode.MEDICATION_NOT_FOUND, () -> service.updatePrescription(
                    PRESCRIPTION_ID, UpdatePrescriptionRequest.builder().items(List.of(catalogItem("X"))).build()));
        }
    }

    // ── PRESCRIPTIONS_UPSERT_STOP_MEDICATION ──

    @Nested
    @DisplayName("PRESCRIPTIONS_UPSERT_STOP_MEDICATION")
    class UpsertStopMedication {

        private UpsertStopMedicationRequest request(List<StopInstructionRequest> rows) {
            return UpsertStopMedicationRequest.builder().donThuocId(PRESCRIPTION_ID).instructions(rows).build();
        }

        private void givenPrescriptionAndSaves() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            when(prescriptionRepository.save(any(Prescription.class))).thenAnswer(inv -> inv.getArgument(0));
            AtomicLong nextId = new AtomicLong(1);
            when(discontinuationRepository.saveAll(anyList())).thenAnswer(inv -> {
                List<MedicationDiscontinuation> rows = inv.getArgument(0);
                rows.forEach(r -> r.setDiscontinuationId(nextId.getAndIncrement()));
                return rows;
            });
        }

        @Test
        @DisplayName("[Happy Path] Saves instructions")
        void upsertStopMedication_saves_instructions() {
            givenPrescriptionAndSaves();

            StopMedicationResponse res = service.upsertStopMedication(request(List.of(
                    stopRow("Cetirizin", "Test kich thich", null),
                    stopRow("Loratadin", "Test kich thich", null))));

            assertTrue(res.getNgungThuocLanSau());
            assertEquals(2, res.getInstructions().size());
            assertEquals("1", res.getInstructions().get(0).getChiDanId());
            verify(discontinuationRepository).deleteByPrescriptionId(PRESCRIPTION_ID);
            ArgumentCaptor<Prescription> saved = ArgumentCaptor.forClass(Prescription.class);
            verify(prescriptionRepository).save(saved.capture());
            assertEquals("Cetirizin, Loratadin", saved.getValue().getMedicationsToStopBeforeFollowUp());
        }

        @Test
        @DisplayName("[Alternate Path] Clears instructions")
        void upsertStopMedication_clears_instructions() {
            givenPrescriptionAndSaves();

            StopMedicationResponse res = service.upsertStopMedication(request(List.of()));

            assertFalse(res.getNgungThuocLanSau());
            assertTrue(res.getInstructions().isEmpty());
            verify(discontinuationRepository).deleteByPrescriptionId(PRESCRIPTION_ID);
            ArgumentCaptor<Prescription> saved = ArgumentCaptor.forClass(Prescription.class);
            verify(prescriptionRepository).save(saved.capture());
            assertNull(saved.getValue().getMedicationsToStopBeforeFollowUp());
        }

        @Test
        @DisplayName("[Alternate Path] Accepts other purpose with description")
        void upsertStopMedication_accepts_other_purpose_with_description() {
            givenPrescriptionAndSaves();

            StopMedicationResponse res = service.upsertStopMedication(
                    request(List.of(stopRow("Cetirizin", "Khac", "Nội soi"))));

            assertEquals("Nội soi", res.getInstructions().get(0).getMucDichKhacGhiRo());
        }

        @Test
        @DisplayName("[Unhappy Path] Other purpose without description")
        void upsertStopMedication_other_purpose_without_description() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));

            assertError(ErrorCode.STOP_PURPOSE_OTHER_DESCRIPTION_REQUIRED,
                    () -> service.upsertStopMedication(request(List.of(stopRow("Cetirizin", "Khac", null)))));
            verify(discontinuationRepository, never()).deleteByPrescriptionId(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid purpose")
        void upsertStopMedication_invalid_purpose() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));

            assertError(ErrorCode.STOP_PURPOSE_INVALID,
                    () -> service.upsertStopMedication(request(List.of(stopRow("Cetirizin", "Test kích thích", null)))));
        }

        @Test
        @DisplayName("[Unhappy Path] Description without other purpose")
        void upsertStopMedication_description_without_other_purpose() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.upsertStopMedication(request(List.of(stopRow("Cetirizin", "Test kich thich", "X")))));
        }

        @Test
        @DisplayName("[Unhappy Path] Negative days")
        void upsertStopMedication_negative_days() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            StopInstructionRequest row = stopRow("Cetirizin", null, null);
            row.setThoiGianNgungNgay(-1);

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.upsertStopMedication(request(List.of(row))));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing medication to stop")
        void upsertStopMedication_missing_medication_to_stop() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Chỉ dẫn thứ 2: thuoc_can_ngung là bắt buộc",
                    () -> service.upsertStopMedication(request(List.of(
                            stopRow("Cetirizin", null, null), stopRow(null, null, null)))));
            verify(discontinuationRepository, never()).deleteByPrescriptionId(any());
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing prescription id")
        void upsertStopMedication_missing_prescription_id() {
            UpsertStopMedicationRequest req = request(List.of());
            req.setDonThuocId(null);

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: don_thuoc_id",
                    () -> service.upsertStopMedication(req));
            verify(prescriptionRepository, never()).findById(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing instructions")
        void upsertStopMedication_missing_instructions() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu tham số bắt buộc: instructions (gửi mảng rỗng để xoá toàn bộ chỉ dẫn)",
                    () -> service.upsertStopMedication(request(null)));
            verify(discontinuationRepository, never()).deleteByPrescriptionId(any());
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void upsertStopMedication_prescription_not_found() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.PRESCRIPTION_NOT_FOUND, () -> service.upsertStopMedication(request(List.of())));
        }
    }

    // ── PRESCRIPTIONS_GET_STOP_MEDICATION ──

    @Nested
    @DisplayName("PRESCRIPTIONS_GET_STOP_MEDICATION")
    class GetStopMedication {

        @Test
        @DisplayName("[Happy Path] Returns instructions")
        void getStopMedication_returns_instructions() {
            Prescription p = prescription();
            p.setStopMedicationAtNextVisit(true);
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(p));
            when(discontinuationRepository.findByPrescriptionIdOrderByDiscontinuationIdAsc(PRESCRIPTION_ID))
                    .thenReturn(List.of(
                            MedicationDiscontinuation.builder().discontinuationId(1L).medicationToStop("A").build(),
                            MedicationDiscontinuation.builder().discontinuationId(2L).medicationToStop("B").build()));

            StopMedicationResponse res = service.getStopMedication(PRESCRIPTION_ID);

            assertEquals(String.valueOf(PRESCRIPTION_ID), res.getDonThuocId());
            assertTrue(res.getNgungThuocLanSau());
            assertEquals(2, res.getInstructions().size());
        }

        @Test
        @DisplayName("[Alternate Path] Returns empty list")
        void getStopMedication_returns_empty_list() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            when(discontinuationRepository.findByPrescriptionIdOrderByDiscontinuationIdAsc(PRESCRIPTION_ID))
                    .thenReturn(List.of());

            StopMedicationResponse res = service.getStopMedication(PRESCRIPTION_ID);

            assertFalse(res.getNgungThuocLanSau());
            assertTrue(res.getInstructions().isEmpty());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing prescription id")
        void getStopMedication_missing_prescription_id() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.getStopMedication(null));
        }

        @Test
        @DisplayName("[Exception Path] Prescription not found")
        void getStopMedication_prescription_not_found() {
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.PRESCRIPTION_NOT_FOUND, () -> service.getStopMedication(PRESCRIPTION_ID));
        }

        @Test
        @DisplayName("[Exception Path] Patient reads another patients prescription")
        void getStopMedication_patient_reads_another_patients_prescription() {
            loginAsPatient(99L);
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getStopMedication(PRESCRIPTION_ID));
        }
    }
}
