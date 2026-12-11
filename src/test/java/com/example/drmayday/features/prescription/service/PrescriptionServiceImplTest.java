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
import com.example.drmayday.features.medicalrecord.service.ExamService;
import com.example.drmayday.features.prescription.dto.CreatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionItemRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionResponse;
import com.example.drmayday.features.prescription.dto.SlidePrescriptionRecordResponse;
import com.example.drmayday.features.prescription.dto.StopInstructionRequest;
import com.example.drmayday.features.prescription.dto.StopMedicationResponse;
import com.example.drmayday.features.prescription.dto.UpdatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.UpsertStopMedicationRequest;
import com.example.drmayday.features.prescription.event.PrescriptionCreatedEvent;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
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
    @Mock private ExamService examService;
    @Mock private ApplicationEventPublisher eventPublisher;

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
        UserPrincipal principal = UserPrincipal.create(patientId, patientId, "0912345678", "benh_nhan");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void loginAsPatientWithPersonId(long userId, long personId, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, "0912345678", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void loginAsDoctor(long userId, long personId, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, "0900000002", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static MedicalRecord slideRecord(long id, long patientId, Long assignedDoctorId, String status) {
        return MedicalRecord.builder()
                .medicalRecordId(id)
                .patientId(patientId)
                .assignedDoctorId(assignedDoctorId)
                .status(status)
                .medicalRecordType("MAN")
                .build();
    }

    private static PrescriptionItemRequest slideItem(String medicineName, String instruction) {
        return PrescriptionItemRequest.builder()
                .medicineName(medicineName)
                .dosage("1 viên")
                .frequency("1 lần/ngày")
                .duration("14 ngày")
                .instruction(instruction)
                .build();
    }

    private static CreatePrescriptionRequest slideCreateRequest(String medicalRecordId, String note, List<PrescriptionItemRequest> items) {
        return CreatePrescriptionRequest.builder()
                .medicalRecordId(medicalRecordId)
                .note(note)
                .items(items)
                .build();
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
            assertEquals(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")), res.getNgayKeDon());
            assertFalse(res.getNgungThuocLanSau());
            assertEquals(2, res.getItems().size());
            assertEquals("T01", res.getItems().get(0).getMaThuoc());
            assertEquals("Thuốc nam", res.getItems().get(1).getTenThuocBoSung());
            assertEquals("1000", res.getItems().get(0).getChiTietId());

            ArgumentCaptor<PrescriptionCreatedEvent> eventCaptor = ArgumentCaptor.forClass(PrescriptionCreatedEvent.class);
            verify(eventPublisher).publishEvent(eventCaptor.capture());
            assertEquals(RECORD_ID, eventCaptor.getValue().medicalRecordId());
            assertEquals(PATIENT_ID, eventCaptor.getValue().patientPersonId());
            assertEquals(PRESCRIPTION_ID, eventCaptor.getValue().prescriptionId());
            assertEquals(2, eventCaptor.getValue().itemCount());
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
            verify(eventPublisher, never()).publishEvent(any());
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
            loginAsDoctor(30L, 99L, "DOCTOR");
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
            loginAsDoctor(30L, 99L, "DOCTOR");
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
            loginAsDoctor(30L, 99L, "DOCTOR");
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

        @Test
        @DisplayName("[Happy Path] Patient with userId != personId reads own record using personId")
        void getPrescriptions_patient_with_distinct_userId_and_personId_reads_own_record() {
            loginAsPatientWithPersonId(999L, PATIENT_ID, "PATIENT");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));
            when(prescriptionRepository.findFiltered(null, RECORD_ID)).thenReturn(List.of());

            assertTrue(service.getPrescriptions(null, RECORD_ID).isEmpty());
        }

        @Test
        @DisplayName("[Exception Path] Patient whose userId matches record patientId but personId differs is rejected with 3106")
        void getPrescriptions_patient_with_matching_userId_but_different_personId_rejected() {
            loginAsPatientWithPersonId(PATIENT_ID, 999L, "PATIENT");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getPrescriptions(null, RECORD_ID));
            verify(prescriptionRepository, never()).findFiltered(any(), any());
        }

        @Test
        @DisplayName("[Exception Path] Unprivileged custom role cannot read another patient's prescriptions")
        void getPrescriptions_unprivileged_custom_role_rejected() {
            loginAsPatientWithPersonId(500L, 999L, "guest");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getPrescriptions(null, RECORD_ID));
            verify(prescriptionRepository, never()).findFiltered(any(), any());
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
            loginAsDoctor(30L, 99L, "DOCTOR");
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
            loginAsDoctor(30L, 99L, "DOCTOR");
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

        @Test
        @DisplayName("[Happy Path] Patient with userId != personId reads stop instructions of own prescription")
        void getStopMedication_patient_with_distinct_userId_and_personId_reads_own_prescription() {
            loginAsPatientWithPersonId(999L, PATIENT_ID, "PATIENT");
            when(prescriptionRepository.findById(PRESCRIPTION_ID)).thenReturn(Optional.of(prescription()));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record(RECORD_ID, PATIENT_ID)));
            when(discontinuationRepository.findByPrescriptionIdOrderByDiscontinuationIdAsc(PRESCRIPTION_ID))
                    .thenReturn(List.of());

            StopMedicationResponse res = service.getStopMedication(PRESCRIPTION_ID);
            assertEquals(String.valueOf(PRESCRIPTION_ID), res.getDonThuocId());
        }
    }

    // ── SLIDE_RX01_CREATE_PRESCRIPTION ──

    @Nested
    @DisplayName("SLIDE_RX01_CREATE_PRESCRIPTION")
    class SlideCreatePrescription {

        private static final long DOCTOR_USER_ID = 30L;
        private static final long DOCTOR_PERSON_ID = 12L;

        @Test
        @DisplayName("[Happy Path] Attaches to latest existing visit without calling bridge, trims text, normalizes blank instruction, falls back created_at")
        void createSlidePrescription_usesLatestVisitAndSavesSlideItems() {
            loginAsDoctor(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");
            MedicalRecord rec = slideRecord(RECORD_ID, PATIENT_ID, DOCTOR_PERSON_ID, "in_progress");
            MedicalVisit latestVisit = MedicalVisit.builder()
                    .medicalVisitId(22L).medicalRecordId(RECORD_ID).visitNumber(2).medicalRecordType("MAN").build();

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(rec));
            when(medicalVisitRepository.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(RECORD_ID))
                    .thenReturn(Optional.of(latestVisit));
            givenSavesAssignIds();

            CreatePrescriptionRequest req = slideCreateRequest(
                    String.valueOf(RECORD_ID),
                    "  Uống thuốc đúng giờ  ",
                    List.of(
                            slideItem("  Bilastine 20mg  ", "  Uống trước ăn 1 giờ  "),
                            slideItem("Cetirizine 10mg", "   ")));

            SlidePrescriptionRecordResponse res = service.createSlidePrescription(req);

            assertEquals(String.valueOf(PRESCRIPTION_ID), res.getId());
            assertEquals(String.valueOf(RECORD_ID), res.getMedicalRecordId());
            assertEquals("Uống thuốc đúng giờ", res.getNote());
            assertNotNull(res.getCreatedAt());
            assertEquals(2, res.getItems().size());
            assertEquals("1000", res.getItems().get(0).getId());
            assertEquals("Bilastine 20mg", res.getItems().get(0).getMedicineName());
            assertEquals("1 viên", res.getItems().get(0).getDosage());
            assertEquals("1 lần/ngày", res.getItems().get(0).getFrequency());
            assertEquals("14 ngày", res.getItems().get(0).getDuration());
            assertEquals("Uống trước ăn 1 giờ", res.getItems().get(0).getInstruction());
            assertNull(res.getItems().get(1).getInstruction());

            verify(examService, never()).ensurePrimaryVisitBridge(any(), any());
            ArgumentCaptor<Prescription> prescriptionCaptor = ArgumentCaptor.forClass(Prescription.class);
            verify(prescriptionRepository).save(prescriptionCaptor.capture());
            assertEquals(22L, prescriptionCaptor.getValue().getMedicalVisitId());
            assertEquals("DANG_DIEU_TRI", prescriptionCaptor.getValue().getPrescriptionStatus());

            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<PrescriptionItem>> itemsCaptor = ArgumentCaptor.forClass(List.class);
            verify(prescriptionItemRepository).saveAll(itemsCaptor.capture());
            assertNull(itemsCaptor.getValue().get(0).getMedicationId());
            assertEquals("Bilastine 20mg", itemsCaptor.getValue().get(0).getAdditionalMedicationName());
            assertEquals("1 lần/ngày", itemsCaptor.getValue().get(0).getFrequency());
            assertEquals("Uống trước ăn 1 giờ", itemsCaptor.getValue().get(0).getInstruction());
            assertNull(itemsCaptor.getValue().get(1).getInstruction());

            ArgumentCaptor<PrescriptionCreatedEvent> eventCaptor = ArgumentCaptor.forClass(PrescriptionCreatedEvent.class);
            verify(eventPublisher).publishEvent(eventCaptor.capture());
            assertEquals(RECORD_ID, eventCaptor.getValue().medicalRecordId());
            assertEquals(PATIENT_ID, eventCaptor.getValue().patientPersonId());
            assertEquals(PRESCRIPTION_ID, eventCaptor.getValue().prescriptionId());
            assertEquals(2, eventCaptor.getValue().itemCount());
        }

        @Test
        @DisplayName("[Happy Path] Bridges initial visit via ExamService when no visit exists yet")
        void createSlidePrescription_noExistingVisit_callsEnsurePrimaryVisitBridge() {
            loginAsDoctor(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "BAC_SI");
            MedicalRecord rec = slideRecord(RECORD_ID, PATIENT_ID, DOCTOR_PERSON_ID, "in_progress");
            MedicalVisit bridged = MedicalVisit.builder()
                    .medicalVisitId(55L).medicalRecordId(RECORD_ID).visitNumber(1).medicalRecordType("MAN").build();

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(rec));
            when(medicalVisitRepository.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(RECORD_ID))
                    .thenReturn(Optional.empty());
            when(examService.ensurePrimaryVisitBridge(RECORD_ID, DOCTOR_PERSON_ID)).thenReturn(bridged);
            givenSavesAssignIds();

            SlidePrescriptionRecordResponse res = service.createSlidePrescription(
                    slideCreateRequest(String.valueOf(RECORD_ID), null, List.of(slideItem("Loratadine 10mg", null))));

            assertEquals(String.valueOf(PRESCRIPTION_ID), res.getId());
            verify(examService).ensurePrimaryVisitBridge(RECORD_ID, DOCTOR_PERSON_ID);
            ArgumentCaptor<Prescription> prescriptionCaptor = ArgumentCaptor.forClass(Prescription.class);
            verify(prescriptionRepository).save(prescriptionCaptor.capture());
            assertEquals(55L, prescriptionCaptor.getValue().getMedicalVisitId());

            ArgumentCaptor<PrescriptionCreatedEvent> eventCaptor = ArgumentCaptor.forClass(PrescriptionCreatedEvent.class);
            verify(eventPublisher).publishEvent(eventCaptor.capture());
            assertEquals(RECORD_ID, eventCaptor.getValue().medicalRecordId());
            assertEquals(PATIENT_ID, eventCaptor.getValue().patientPersonId());
            assertEquals(PRESCRIPTION_ID, eventCaptor.getValue().prescriptionId());
            assertEquals(1, eventCaptor.getValue().itemCount());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing or invalid medical_record_id and non-existent record 9994")
        void createSlidePrescription_missingInvalidOrNotFoundRecord() {
            loginAsDoctor(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createSlidePrescription(slideCreateRequest("   ", null, List.of(slideItem("A", null)))));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createSlidePrescription(slideCreateRequest("abc", null, List.of(slideItem("A", null)))));

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.SLIDE_NOT_FOUND,
                    () -> service.createSlidePrescription(slideCreateRequest("999", null, List.of(slideItem("A", null)))));
        }

        @Test
        @DisplayName("[Unhappy Path] Unassigned record, other doctor, or non-assigned ADMIN throws SLIDE_FORBIDDEN 1009")
        void createSlidePrescription_unauthorizedDoctorOrAdmin_throws1009() {
            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, null, "pending")));
            loginAsDoctor(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");
            assertError(ErrorCode.SLIDE_FORBIDDEN,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(slideItem("A", null)))));

            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, 77L, "in_progress")));
            assertError(ErrorCode.SLIDE_FORBIDDEN,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(slideItem("A", null)))));

            loginAsDoctor(1L, 1L, "ADMIN");
            assertError(ErrorCode.SLIDE_FORBIDDEN,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(slideItem("A", null)))));
            verify(prescriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Completed or cancelled medical record throws SLIDE_CONFLICT 1010")
        void createSlidePrescription_terminalRecord_throws1010() {
            loginAsDoctor(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");

            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, DOCTOR_PERSON_ID, "completed")));
            assertError(ErrorCode.SLIDE_CONFLICT,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(slideItem("A", null)))));

            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, DOCTOR_PERSON_ID, "cancelled")));
            assertError(ErrorCode.SLIDE_CONFLICT,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(slideItem("A", null)))));
            verify(examService, never()).ensurePrimaryVisitBridge(any(), any());
            verify(prescriptionRepository, never()).save(any());
            verify(eventPublisher, never()).publishEvent(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Empty items and missing/oversized Slide item fields return 8001/2001/2003")
        void createSlidePrescription_invalidItems_throwsExpectedErrors() {
            loginAsDoctor(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");
            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, DOCTOR_PERSON_ID, "in_progress")));

            assertError(ErrorCode.PRESCRIPTION_ITEMS_EMPTY,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of())));

            PrescriptionItemRequest noName = slideItem("   ", null);
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(noName))));

            PrescriptionItemRequest noFreq = slideItem("Bilastine", null);
            noFreq.setFrequency("  ");
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(noFreq))));

            PrescriptionItemRequest longFreq = slideItem("Bilastine", null);
            longFreq.setFrequency("x".repeat(101));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createSlidePrescription(slideCreateRequest("1", null, List.of(longFreq))));
            verify(prescriptionRepository, never()).save(any());
        }
    }

    // ── SLIDE_GET_PRESCRIPTIONS_BY_MEDICAL_RECORD ──

    @Nested
    @DisplayName("SLIDE_GET_PRESCRIPTIONS_BY_MEDICAL_RECORD")
    class SlideGetPrescriptionsByMedicalRecord {

        @Test
        @DisplayName("[Happy Path] Patient owner with userId != personId reads Slide and legacy prescriptions with fallbacks")
        void getSlidePrescriptions_patientOwner_mapsSlideAndLegacyItems() {
            loginAsPatientWithPersonId(999L, PATIENT_ID, "PATIENT");
            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, 12L, "in_progress")));

            OffsetDateTime created = OffsetDateTime.parse("2026-12-01T04:30:00Z");
            Prescription p1 = Prescription.builder()
                    .prescriptionId(100L)
                    .medicalRecordId(RECORD_ID)
                    .medicalVisitId(VISIT_ID)
                    .prescriptionDate(LocalDate.of(2026, 12, 1))
                    .prescriptionStatus("DANG_DIEU_TRI")
                    .treatmentNotes("Uống sau ăn")
                    .createdAt(created)
                    .build();
            Prescription p2 = Prescription.builder()
                    .prescriptionId(101L)
                    .medicalRecordId(RECORD_ID)
                    .medicalVisitId(VISIT_ID)
                    .prescriptionDate(LocalDate.of(2026, 11, 20))
                    .prescriptionStatus("DANG_DIEU_TRI")
                    .treatmentNotes(null)
                    .createdAt(null)
                    .build();

            when(prescriptionRepository.findFiltered(null, RECORD_ID)).thenReturn(List.of(p1, p2));
            when(prescriptionItemRepository.findByPrescriptionIdInOrderByPrescriptionItemIdAsc(List.of(100L, 101L)))
                    .thenReturn(List.of(
                            PrescriptionItem.builder()
                                    .prescriptionItemId(1L).prescriptionId(100L)
                                    .additionalMedicationName("Bilastine 20mg")
                                    .dosage("1 viên").frequency("1 lần/ngày").usageDuration("14 ngày")
                                    .instruction("Trước ăn 1 giờ")
                                    .build(),
                            PrescriptionItem.builder()
                                    .prescriptionItemId(2L).prescriptionId(101L)
                                    .medicationId("T01")
                                    .medication(Medication.builder().medicationId("T01").medicationName("Cetirizin 10mg").build())
                                    .dosage("1 viên").frequency(null).usageDuration("7 ngày")
                                    .build(),
                            PrescriptionItem.builder()
                                    .prescriptionItemId(3L).prescriptionId(101L)
                                    .medicationId("T02")
                                    .dosage("2 viên").frequency(null).usageDuration("5 ngày")
                                    .build(),
                            PrescriptionItem.builder()
                                    .prescriptionItemId(4L).prescriptionId(101L)
                                    .medicationId("T03")
                                    .dosage("1 viên").frequency(null).usageDuration("3 ngày")
                                    .build()));
            when(medicationRepository.findAllById(anyIterable()))
                    .thenReturn(List.of(Medication.builder().medicationId("T02").medicationName("Loratadine 10mg").build()));

            List<SlidePrescriptionRecordResponse> res = service.getSlidePrescriptionsByMedicalRecord(String.valueOf(RECORD_ID));

            assertEquals(2, res.size());
            assertEquals("100", res.get(0).getId());
            assertEquals("1", res.get(0).getMedicalRecordId());
            assertEquals("Uống sau ăn", res.get(0).getNote());
            assertEquals(created, res.get(0).getCreatedAt());
            assertEquals(1, res.get(0).getItems().size());
            assertEquals("Bilastine 20mg", res.get(0).getItems().get(0).getMedicineName());
            assertEquals("1 lần/ngày", res.get(0).getItems().get(0).getFrequency());
            assertEquals("Trước ăn 1 giờ", res.get(0).getItems().get(0).getInstruction());

            assertEquals("101", res.get(1).getId());
            assertNull(res.get(1).getNote());
            assertNotNull(res.get(1).getCreatedAt());
            assertEquals(3, res.get(1).getItems().size());
            assertEquals("Cetirizin 10mg", res.get(1).getItems().get(0).getMedicineName());
            assertEquals("", res.get(1).getItems().get(0).getFrequency());
            assertEquals("Loratadine 10mg", res.get(1).getItems().get(1).getMedicineName());
            assertEquals("", res.get(1).getItems().get(1).getFrequency());
            assertEquals("T03", res.get(1).getItems().get(2).getMedicineName());
        }

        @Test
        @DisplayName("[Happy Path] Doctor and Admin can read medical record prescriptions and empty list returns []")
        void getSlidePrescriptions_doctorOrAdmin_returnsEmptyListWhenNone() {
            loginAsDoctor(30L, 99L, "DOCTOR");
            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, 12L, "in_progress")));
            when(prescriptionRepository.findFiltered(null, RECORD_ID)).thenReturn(List.of());

            List<SlidePrescriptionRecordResponse> res = service.getSlidePrescriptionsByMedicalRecord("1");
            assertTrue(res.isEmpty());
            verify(prescriptionItemRepository, never()).findByPrescriptionIdInOrderByPrescriptionItemIdAsc(anyCollection());
        }

        @Test
        @DisplayName("[Unhappy Path] Non-owner patient gets SLIDE_FORBIDDEN 1009; missing or invalid record gets 9994")
        void getSlidePrescriptions_forbiddenOrNotFound() {
            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, 12L, "in_progress")));
            loginAsPatientWithPersonId(PATIENT_ID, 999L, "PATIENT");

            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.getSlidePrescriptionsByMedicalRecord("1"));
            verify(prescriptionRepository, never()).findFiltered(any(), any());

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.getSlidePrescriptionsByMedicalRecord("999"));
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.getSlidePrescriptionsByMedicalRecord("mr-missing"));

            loginAsPatientWithPersonId(500L, 999L, "guest");
            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, 12L, "in_progress")));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.getSlidePrescriptionsByMedicalRecord("1"));
        }

        @Test
        @DisplayName("[Timezone] createSlidePrescription defaults prescriptionDate using Asia/Ho_Chi_Minh clock")
        void createSlidePrescription_usesClinicTimezoneClock() {
            Clock utcEveningClock = Clock.fixed(Instant.parse("2026-12-10T18:30:00Z"), ZoneOffset.UTC);
            PrescriptionServiceImpl zonedService = new PrescriptionServiceImpl(
                    prescriptionRepository, prescriptionItemRepository, medicationRepository,
                    discontinuationRepository, medicalRecordRepository, medicalVisitRepository,
                    examService, eventPublisher, utcEveningClock);
            UserPrincipal doctor = UserPrincipal.create(30L, 12L, "0900000001", "bac_si");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(doctor, null, doctor.getAuthorities()));

            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(slideRecord(RECORD_ID, PATIENT_ID, 12L, "in_progress")));
            when(medicalVisitRepository.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(RECORD_ID))
                    .thenReturn(Optional.of(visit(VISIT_ID, RECORD_ID)));
            when(prescriptionRepository.save(any(Prescription.class))).thenAnswer(inv -> {
                Prescription p = inv.getArgument(0);
                p.setPrescriptionId(PRESCRIPTION_ID);
                return p;
            });
            when(prescriptionItemRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

            var req = slideCreateRequest("1", "Test", List.of(slideItem("Cetirizin", null)));

            SlidePrescriptionRecordResponse res = zonedService.createSlidePrescription(req);

            ArgumentCaptor<Prescription> captor = ArgumentCaptor.forClass(Prescription.class);
            verify(prescriptionRepository).save(captor.capture());
            assertEquals(LocalDate.of(2026, 12, 11), captor.getValue().getPrescriptionDate());
            assertEquals("100", res.getId());
        }
    }
}
