package com.example.drmayday.features.labrequest.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.LabRequest;
import com.example.drmayday.entity.LabRequestItem;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.features.labrequest.dto.CreateLabRequestPayload;
import com.example.drmayday.features.labrequest.dto.LabRequestItemInputDto;
import com.example.drmayday.features.labrequest.dto.LabRequestItemResultResponse;
import com.example.drmayday.features.labrequest.dto.LabRequestRecordResponse;
import com.example.drmayday.features.labrequest.dto.UpdateLabResultRequest;
import com.example.drmayday.features.labrequest.event.LabResultRecordedEvent;
import com.example.drmayday.repository.LabRequestItemRepository;
import com.example.drmayday.repository.LabRequestRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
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

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LabRequestServiceImplTest {

    private static final long RECORD_ID = 101L;
    private static final long PATIENT_PERSON_ID = 9L;
    private static final long PATIENT_USER_ID = 50L;
    private static final long DOCTOR_PERSON_ID = 12L;
    private static final long DOCTOR_USER_ID = 30L;
    private static final long LAB_REQUEST_ID = 70L;
    private static final long LAB_ITEM_ID = 200L;

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    @Mock
    private LabRequestRepository labRequestRepository;

    @Mock
    private LabRequestItemRepository labRequestItemRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private LabRequestServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(long userId, long personId, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, "0900000001", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static MedicalRecord record(String status, Long assignedDoctorId) {
        return MedicalRecord.builder()
                .medicalRecordId(RECORD_ID)
                .patientId(PATIENT_PERSON_ID)
                .medicalRecordType("MAN")
                .status(status)
                .assignedDoctorId(assignedDoctorId)
                .createdAt(OffsetDateTime.parse("2026-12-01T02:00:00Z"))
                .updatedAt(OffsetDateTime.parse("2026-12-01T02:00:00Z"))
                .build();
    }

    private static void assertError(ErrorCode expected, Executable executable) {
        AppException ex = assertThrows(AppException.class, executable);
        assertEquals(expected, ex.getErrorCode());
    }

    @Nested
    @DisplayName("CreateLabRequest")
    class CreateLabRequestTests {

        @Test
        @DisplayName("[Happy Path] Assigned doctor creates lab request and fallback createdAt stays non-null")
        void createLabRequest_assignedDoctor_savesAndReturnsRecord() {
            loginAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", DOCTOR_PERSON_ID)));
            when(labRequestRepository.saveAndFlush(any(LabRequest.class))).thenAnswer(inv -> {
                LabRequest lr = inv.getArgument(0);
                lr.setLabRequestId(LAB_REQUEST_ID);
                lr.setCreatedAt(null); // Verify non-null fallback when entity createdAt is null in tests
                return lr;
            });
            AtomicLong seq = new AtomicLong(LAB_ITEM_ID);
            when(labRequestItemRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> {
                List<LabRequestItem> items = inv.getArgument(0);
                items.forEach(item -> item.setLabRequestItemId(seq.getAndIncrement()));
                return items;
            });

            CreateLabRequestPayload payload = CreateLabRequestPayload.builder()
                    .medicalRecordId("101")
                    .note("  Xét nghiệm thường quy  ")
                    .items(List.of(
                            LabRequestItemInputDto.builder().testName("  IgE toàn phần ").description("Nhịn ăn").build(),
                            LabRequestItemInputDto.builder().testName("CRP").description(" ").build()
                    ))
                    .build();

            LabRequestRecordResponse result = service.createLabRequest(payload);

            assertEquals("70", result.getId());
            assertEquals("101", result.getMedicalRecordId());
            assertEquals("Xét nghiệm thường quy", result.getNote());
            assertNotNull(result.getCreatedAt());
            assertEquals(2, result.getItems().size());
            assertEquals("200", result.getItems().get(0).getId());
            assertEquals("IgE toàn phần", result.getItems().get(0).getTestName());
            assertNull(result.getItems().get(0).getResultId());
            assertNotNull(result.getItems().get(0).getUpdatedAt());
            assertNull(result.getItems().get(1).getDescription());

            ArgumentCaptor<LabRequest> requestCaptor = ArgumentCaptor.forClass(LabRequest.class);
            verify(labRequestRepository).saveAndFlush(requestCaptor.capture());
            assertEquals(DOCTOR_PERSON_ID, requestCaptor.getValue().getOrderingDoctorId());
        }

        @Test
        @DisplayName("[Security] Unclaimed or other doctor returns SLIDE_FORBIDDEN (1009)")
        void createLabRequest_unassignedOrOtherDoctor_throws1009() {
            loginAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", 99L)));

            CreateLabRequestPayload payload = CreateLabRequestPayload.builder()
                    .medicalRecordId("101")
                    .items(List.of(LabRequestItemInputDto.builder().testName("CRP").build()))
                    .build();

            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.createLabRequest(payload));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("pending", null)));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.createLabRequest(payload));

            verify(labRequestRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Closed record returns 1010; missing record returns 9994; empty/invalid input returns 2001/2003")
        void createLabRequest_errors() {
            loginAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("completed", DOCTOR_PERSON_ID)));
            CreateLabRequestPayload validPayload = CreateLabRequestPayload.builder()
                    .medicalRecordId("101")
                    .items(List.of(LabRequestItemInputDto.builder().testName("CRP").build()))
                    .build();
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.createLabRequest(validPayload));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("cancelled", DOCTOR_PERSON_ID)));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.createLabRequest(validPayload));

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            CreateLabRequestPayload missingRecord = CreateLabRequestPayload.builder()
                    .medicalRecordId("999")
                    .items(List.of(LabRequestItemInputDto.builder().testName("CRP").build()))
                    .build();
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.createLabRequest(missingRecord));

            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.createLabRequest(
                    CreateLabRequestPayload.builder()
                            .medicalRecordId("bad-id")
                            .items(List.of(LabRequestItemInputDto.builder().testName("CRP").build()))
                            .build()));

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.createLabRequest(
                    CreateLabRequestPayload.builder().medicalRecordId("101").items(List.of()).build()));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createLabRequest(
                    CreateLabRequestPayload.builder()
                            .medicalRecordId("101")
                            .items(List.of(LabRequestItemInputDto.builder().testName("A".repeat(256)).build()))
                            .build()));
        }
    }

    @Nested
    @DisplayName("GetLabRequestsByMedicalRecord")
    class GetLabRequestsTests {

        @Test
        @DisplayName("[Happy Path] Patient owner (personId != userId) gets newest requests first with ASC items and result_id rules")
        void getLabRequests_patientOwner_returnsMappedRecords() {
            loginAs(PATIENT_USER_ID, PATIENT_PERSON_ID, "PATIENT");
            OffsetDateTime t1 = OffsetDateTime.parse("2026-12-01T04:00:00Z");
            OffsetDateTime t2 = OffsetDateTime.parse("2026-12-01T05:00:00Z");
            OffsetDateTime resultAt = OffsetDateTime.parse("2026-12-01T06:00:00Z");

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", DOCTOR_PERSON_ID)));
            LabRequest newer = LabRequest.builder()
                    .labRequestId(72L).medicalRecordId(RECORD_ID).note("Phiếu mới").createdAt(t2).updatedAt(t2).build();
            LabRequest older = LabRequest.builder()
                    .labRequestId(71L).medicalRecordId(RECORD_ID).note("Phiếu cũ").createdAt(t1).updatedAt(t1).build();
            when(labRequestRepository.findByMedicalRecordIdOrderByCreatedAtDescLabRequestIdDesc(RECORD_ID))
                    .thenReturn(List.of(newer, older));

            LabRequestItem itemWithResult = LabRequestItem.builder()
                    .labRequestItemId(201L)
                    .labRequestId(72L)
                    .testName("CRP")
                    .resultValue("5.2")
                    .resultNote("Bình thường")
                    .resultAt(resultAt)
                    .createdAt(t2)
                    .updatedAt(t2)
                    .build();
            LabRequestItem itemWithoutResult = LabRequestItem.builder()
                    .labRequestItemId(202L)
                    .labRequestId(72L)
                    .testName("TSH")
                    .createdAt(t2)
                    .updatedAt(t2)
                    .build();
            when(labRequestItemRepository.findByLabRequestIdInOrderByLabRequestItemIdAsc(List.of(72L, 71L)))
                    .thenReturn(List.of(itemWithResult, itemWithoutResult));

            List<LabRequestRecordResponse> responses = service.getLabRequestsByMedicalRecord("101");

            assertEquals(2, responses.size());
            assertEquals("72", responses.get(0).getId());
            assertEquals("71", responses.get(1).getId());
            assertEquals(2, responses.get(0).getItems().size());
            assertEquals("lab-res-201", responses.get(0).getItems().get(0).getResultId());
            assertEquals(resultAt, responses.get(0).getItems().get(0).getUpdatedAt());
            assertNull(responses.get(0).getItems().get(1).getResultId());
            assertEquals(t2, responses.get(0).getItems().get(1).getUpdatedAt());
            assertEquals(0, responses.get(1).getItems().size());
        }

        @Test
        @DisplayName("[Security] Patient whose userId matches patientId but personId differs is rejected with 1009")
        void getLabRequests_otherPatient_throws1009() {
            // userId == PATIENT_PERSON_ID (9L) but personId == 99L -> must check personId and reject!
            loginAs(PATIENT_PERSON_ID, 99L, "benh_nhan");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", DOCTOR_PERSON_ID)));

            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.getLabRequestsByMedicalRecord("101"));
        }

        @Test
        @DisplayName("[Security & Happy Path] Doctor can read; Nurse/other non-doctor role gets 1009; missing record gets 9994")
        void getLabRequests_rolesAndNotFound() {
            loginAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "bac_si");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", 99L)));
            when(labRequestRepository.findByMedicalRecordIdOrderByCreatedAtDescLabRequestIdDesc(RECORD_ID))
                    .thenReturn(List.of());
            assertEquals(0, service.getLabRequestsByMedicalRecord("101").size());

            loginAs(77L, 77L, "dieu_duong");
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.getLabRequestsByMedicalRecord("101"));

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.getLabRequestsByMedicalRecord("999"));
        }
    }

    @Nested
    @DisplayName("UpdateLabResult")
    class UpdateLabResultTests {

        @Test
        @DisplayName("[Happy Path] Assigned doctor updates result, generates result_id, and publishes LabResultRecordedEvent")
        void updateLabResult_assignedDoctor_updatesAndPublishesEvent() {
            loginAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");
            LabRequestItem existing = LabRequestItem.builder()
                    .labRequestItemId(LAB_ITEM_ID)
                    .labRequestId(LAB_REQUEST_ID)
                    .testName("IgE toàn phần")
                    .createdAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .updatedAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .build();
            LabRequest parent = LabRequest.builder()
                    .labRequestId(LAB_REQUEST_ID)
                    .medicalRecordId(RECORD_ID)
                    .orderingDoctorId(DOCTOR_PERSON_ID)
                    .build();

            when(labRequestItemRepository.findById(LAB_ITEM_ID)).thenReturn(Optional.of(existing));
            when(labRequestRepository.findById(LAB_REQUEST_ID)).thenReturn(Optional.of(parent));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", DOCTOR_PERSON_ID)));
            when(labRequestItemRepository.saveAndFlush(any(LabRequestItem.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateLabResultRequest req = UpdateLabResultRequest.builder()
                    .labRequestItemId("200")
                    .resultValue("  180 IU/mL ")
                    .resultNote("  Tăng nhẹ ")
                    .build();

            LabRequestItemResultResponse res = service.updateLabResult("200", req);

            assertEquals("200", res.getId());
            assertEquals("lab-res-200", res.getResultId());
            assertEquals("180 IU/mL", res.getResultValue());
            assertEquals("Tăng nhẹ", res.getResultNote());
            assertNotNull(res.getUpdatedAt());
            assertEquals(DOCTOR_PERSON_ID, existing.getConcludingDoctorId());
            assertNotNull(existing.getResultAt());

            ArgumentCaptor<LabResultRecordedEvent> eventCaptor = ArgumentCaptor.forClass(LabResultRecordedEvent.class);
            verify(eventPublisher).publishEvent(eventCaptor.capture());
            LabResultRecordedEvent event = eventCaptor.getValue();
            assertEquals(RECORD_ID, event.medicalRecordId());
            assertEquals(PATIENT_PERSON_ID, event.patientPersonId());
            assertEquals(LAB_ITEM_ID, event.labRequestItemId());
            assertEquals("IgE toàn phần", event.testName());
            assertEquals("180 IU/mL", event.resultValue());
        }

        @Test
        @DisplayName("[Alternate Path] Re-updating result on active record overwrites note and publishes event again")
        void updateLabResult_activeRecord_allowsOverwriteAndRepublishes() {
            loginAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");
            LabRequestItem existing = LabRequestItem.builder()
                    .labRequestItemId(LAB_ITEM_ID)
                    .labRequestId(LAB_REQUEST_ID)
                    .testName("CRP")
                    .resultValue("10.0")
                    .resultNote("Ghi chú cũ")
                    .build();
            when(labRequestItemRepository.findById(LAB_ITEM_ID)).thenReturn(Optional.of(existing));
            when(labRequestRepository.findById(LAB_REQUEST_ID)).thenReturn(Optional.of(
                    LabRequest.builder().labRequestId(LAB_REQUEST_ID).medicalRecordId(RECORD_ID).build()));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", DOCTOR_PERSON_ID)));
            when(labRequestItemRepository.saveAndFlush(any(LabRequestItem.class))).thenAnswer(inv -> inv.getArgument(0));

            LabRequestItemResultResponse res = service.updateLabResult("200",
                    UpdateLabResultRequest.builder().resultValue("4.5").resultNote(null).build());

            assertEquals("4.5", res.getResultValue());
            assertNull(res.getResultNote());
            verify(eventPublisher).publishEvent(any(LabResultRecordedEvent.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing item 9994, closed record 1010, wrong doctor 1009, blank value 2001")
        void updateLabResult_errorCases() {
            loginAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "DOCTOR");

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.updateLabResult("200",
                    UpdateLabResultRequest.builder().resultValue("  ").build()));

            when(labRequestItemRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.updateLabResult("999",
                    UpdateLabResultRequest.builder().resultValue("Am tinh").build()));

            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.updateLabResult("invalid",
                    UpdateLabResultRequest.builder().resultValue("Am tinh").build()));

            LabRequestItem existing = LabRequestItem.builder()
                    .labRequestItemId(LAB_ITEM_ID)
                    .labRequestId(LAB_REQUEST_ID)
                    .testName("CRP")
                    .build();
            when(labRequestItemRepository.findById(LAB_ITEM_ID)).thenReturn(Optional.of(existing));
            when(labRequestRepository.findById(LAB_REQUEST_ID)).thenReturn(Optional.of(
                    LabRequest.builder().labRequestId(LAB_REQUEST_ID).medicalRecordId(RECORD_ID).build()));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("completed", DOCTOR_PERSON_ID)));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.updateLabResult("200",
                    UpdateLabResultRequest.builder().resultValue("Am tinh").build()));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record("in_progress", 99L)));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.updateLabResult("200",
                    UpdateLabResultRequest.builder().resultValue("Am tinh").build()));

            verifyNoInteractions(eventPublisher);
        }
    }
}
