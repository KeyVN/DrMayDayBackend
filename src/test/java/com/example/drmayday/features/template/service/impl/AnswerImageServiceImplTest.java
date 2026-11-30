package com.example.drmayday.features.template.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.AnswerImage;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.FormQuestion;
import com.example.drmayday.entity.FormQuestionOption;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.features.media.service.StorageService;
import com.example.drmayday.features.template.dto.AnswerImageLinkResponse;
import com.example.drmayday.features.template.dto.LinkAnswerImageRequest;
import com.example.drmayday.repository.AnswerImageRepository;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.FormQuestionOptionRepository;
import com.example.drmayday.repository.FormQuestionRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnswerImageServiceImplTest {

    @Mock
    private AnswerImageRepository answerImageRepository;
    @Mock
    private FormQuestionRepository formQuestionRepository;
    @Mock
    private FormQuestionOptionRepository formQuestionOptionRepository;
    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private MedicalRecordRepository medicalRecordRepository;
    @Mock
    private StorageService storageService;

    @InjectMocks
    private AnswerImageServiceImpl answerImageService;

    private static final Long ACCOUNT_ID = 50L;
    private static final Long PATIENT_PERSON_ID = 2L;
    private static final Long OTHER_ACCOUNT_ID = 88L;
    private static final Long OTHER_PERSON_ID = 99L;
    private static final Long DOCTOR_ACCOUNT_ID = 30L;
    private static final Long DOCTOR_PERSON_ID = 3L;
    private static final Long RECORD_ID = 10L;
    private static final Long ATTACHMENT_ID = 12L;

    @BeforeEach
    void setUp() {
        setSecurityUser(ACCOUNT_ID, PATIENT_PERSON_ID, "0912345678", "benh_nhan");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setSecurityUser(Long userId, Long personId, String phone, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, phone, role);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private static FormQuestion sampleQuestion(String id, String type, boolean allowImage, Integer maxImages) {
        return FormQuestion.builder()
                .questionId(id)
                .sectionId("sec-patient-1")
                .questionText("Question " + id)
                .questionType(type)
                .allowImage(allowImage)
                .required(true)
                .displayOrder(1)
                .maxImages(maxImages)
                .build();
    }

    private static Attachment sampleAttachment(Long id, Long accountId, Long medicalRecordId) {
        return Attachment.builder()
                .attachmentId(id)
                .accountId(accountId)
                .medicalRecordId(medicalRecordId)
                .originalFileName("rash.jpg")
                .storagePath("attachments/rash.jpg")
                .url("http://localhost:9000/drmayday/attachments/rash.jpg")
                .fileFormat("jpg")
                .mediaType("IMAGE")
                .sizeBytes(2048L)
                .purposeCategory("dynamic_form")
                .fileDescription("Ảnh nốt mẩn")
                .createdAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                .updatedAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                .build();
    }

    private static MedicalRecord sampleRecord(Long id, Long patientId, String status) {
        return MedicalRecord.builder()
                .medicalRecordId(id)
                .patientId(patientId)
                .medicalRecordType("MAN")
                .status(status)
                .build();
    }

    @Nested
    @DisplayName("LINK_ANSWER_IMAGE")
    class LinkAnswerImageTests {

        @Test
        @DisplayName("[Happy Path] Phase 1 draft link (medical_record_id == null) saves accountId and resolves attachment")
        void linkAnswerImage_phase1Draft_returnsLinkWithoutMedicalRecordId() {
            FormQuestion question = sampleQuestion("q-has-rash", "radio", true, 2);
            Attachment attachment = sampleAttachment(ATTACHMENT_ID, ACCOUNT_ID, null);

            when(formQuestionRepository.findById("q-has-rash")).thenReturn(Optional.of(question));
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(attachment));
            when(answerImageRepository.findFirstByAccountIdAndMedicalRecordIdIsNullAndQuestionIdAndAttachmentId(
                    ACCOUNT_ID, "q-has-rash", ATTACHMENT_ID)).thenReturn(Optional.empty());
            when(answerImageRepository.countByAccountIdAndMedicalRecordIdIsNullAndQuestionId(
                    ACCOUNT_ID, "q-has-rash")).thenReturn(1L);
            when(answerImageRepository.saveAndFlush(any(AnswerImage.class))).thenAnswer(inv -> {
                AnswerImage entity = inv.getArgument(0);
                assertThat(entity.getMedicalRecordId()).isNull();
                assertThat(entity.getAccountId()).isEqualTo(ACCOUNT_ID);
                entity.setAnswerImageId(101L);
                return entity;
            });
            when(storageService.resolvePublicUrl(ATTACHMENT_ID, attachment.getUrl(), attachment.getStoragePath()))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/12/content");

            LinkAnswerImageRequest request = LinkAnswerImageRequest.builder()
                    .questionId("q-has-rash")
                    .optionValue("yes")
                    .attachmentId("12")
                    .build();

            AnswerImageLinkResponse response = answerImageService.linkAnswerImage(request);

            assertThat(response.getId()).isEqualTo("101");
            assertThat(response.getMedicalRecordId()).isNull();
            assertThat(response.getQuestionId()).isEqualTo("q-has-rash");
            assertThat(response.getOptionValue()).isEqualTo("yes");
            assertThat(response.getAttachmentId()).isEqualTo("12");
            assertThat(response.getAttachment().getFileUrl())
                    .isEqualTo("http://localhost:8080/api/v1/image-attachments/12/content");
            assertThat(response.getAttachment().getMimeType()).isEqualTo("image/jpeg");
        }

        @Test
        @DisplayName("[Happy Path] Phase 2 link (medical_record_id != null) checks personId ownership and links to record")
        void linkAnswerImage_phase2WithRecord_returnsLinkWithMedicalRecordId() {
            FormQuestion question = sampleQuestion("q-extra-photo", "image_upload", true, 3);
            MedicalRecord record = sampleRecord(RECORD_ID, PATIENT_PERSON_ID, "pending");
            Attachment attachment = sampleAttachment(ATTACHMENT_ID, ACCOUNT_ID, RECORD_ID);

            when(formQuestionRepository.findById("q-extra-photo")).thenReturn(Optional.of(question));
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(attachment));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
            when(answerImageRepository.findFirstByMedicalRecordIdAndQuestionIdAndAttachmentId(
                    RECORD_ID, "q-extra-photo", ATTACHMENT_ID)).thenReturn(Optional.empty());
            when(answerImageRepository.countByMedicalRecordIdAndQuestionId(RECORD_ID, "q-extra-photo"))
                    .thenReturn(0L);
            when(answerImageRepository.saveAndFlush(any(AnswerImage.class))).thenAnswer(inv -> {
                AnswerImage entity = inv.getArgument(0);
                entity.setAnswerImageId(102L);
                return entity;
            });
            when(storageService.resolvePublicUrl(any(), any(), any())).thenReturn(attachment.getUrl());

            LinkAnswerImageRequest request = LinkAnswerImageRequest.builder()
                    .medicalRecordId("10")
                    .questionId("q-extra-photo")
                    .attachmentId("12")
                    .build();

            AnswerImageLinkResponse response = answerImageService.linkAnswerImage(request);

            assertThat(response.getId()).isEqualTo("102");
            assertThat(response.getMedicalRecordId()).isEqualTo("10");
        }

        @Test
        @DisplayName("[Alternate Path] Allows upload when question allowImage=false but an option triggers image upload")
        void linkAnswerImage_optionTriggeredUpload_succeeds() {
            FormQuestion question = sampleQuestion("q-triggers", "checkbox", false, null);
            FormQuestionOption triggerOption = FormQuestionOption.builder()
                    .optionId("opt-trig-drug")
                    .questionId("q-triggers")
                    .optionValue("drug")
                    .optionLabel("Thuốc điều trị")
                    .triggerImageUpload(true)
                    .displayOrder(3)
                    .build();
            Attachment attachment = sampleAttachment(ATTACHMENT_ID, ACCOUNT_ID, null);

            when(formQuestionRepository.findById("q-triggers")).thenReturn(Optional.of(question));
            when(formQuestionOptionRepository.findByQuestionIdOrderByDisplayOrderAsc("q-triggers"))
                    .thenReturn(List.of(triggerOption));
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(attachment));
            when(answerImageRepository.findFirstByAccountIdAndMedicalRecordIdIsNullAndQuestionIdAndAttachmentId(
                    ACCOUNT_ID, "q-triggers", ATTACHMENT_ID)).thenReturn(Optional.empty());
            when(answerImageRepository.saveAndFlush(any(AnswerImage.class))).thenAnswer(inv -> {
                AnswerImage entity = inv.getArgument(0);
                entity.setAnswerImageId(103L);
                return entity;
            });
            when(storageService.resolvePublicUrl(any(), any(), any())).thenReturn(attachment.getUrl());

            AnswerImageLinkResponse response = answerImageService.linkAnswerImage(
                    LinkAnswerImageRequest.builder()
                            .questionId("q-triggers")
                            .optionValue("drug")
                            .attachmentId("12")
                            .build());

            assertThat(response.getId()).isEqualTo("103");
        }

        @Test
        @DisplayName("[Alternate Path] Returns existing link idempotently on retry before checking max_images")
        void linkAnswerImage_duplicateAttachmentOnSameQuestion_returnsExistingIdempotently() {
            FormQuestion question = sampleQuestion("q-has-rash", "radio", true, 1);
            Attachment attachment = sampleAttachment(ATTACHMENT_ID, ACCOUNT_ID, null);
            AnswerImage existing = AnswerImage.builder()
                    .answerImageId(77L)
                    .accountId(ACCOUNT_ID)
                    .questionId("q-has-rash")
                    .optionValue("yes")
                    .attachmentId(ATTACHMENT_ID)
                    .createdAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .build();

            when(formQuestionRepository.findById("q-has-rash")).thenReturn(Optional.of(question));
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(attachment));
            when(answerImageRepository.findFirstByAccountIdAndMedicalRecordIdIsNullAndQuestionIdAndAttachmentId(
                    ACCOUNT_ID, "q-has-rash", ATTACHMENT_ID)).thenReturn(Optional.of(existing));
            when(storageService.resolvePublicUrl(any(), any(), any())).thenReturn(attachment.getUrl());

            AnswerImageLinkResponse response = answerImageService.linkAnswerImage(
                    LinkAnswerImageRequest.builder()
                            .questionId("q-has-rash")
                            .optionValue("yes")
                            .attachmentId("12")
                            .build());

            assertThat(response.getId()).isEqualTo("77");
            verify(answerImageRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Throws SLIDE_ATTACHMENT_LIMIT (1008) when max_images reached in Phase 1 or Phase 2")
        void linkAnswerImage_exceedsMaxImages_throws1008InBothPhases() {
            FormQuestion question = sampleQuestion("q-has-rash", "radio", true, 2);
            Attachment draftAtt = sampleAttachment(ATTACHMENT_ID, ACCOUNT_ID, null);

            when(formQuestionRepository.findById("q-has-rash")).thenReturn(Optional.of(question));
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(draftAtt));
            when(answerImageRepository.findFirstByAccountIdAndMedicalRecordIdIsNullAndQuestionIdAndAttachmentId(
                    ACCOUNT_ID, "q-has-rash", ATTACHMENT_ID)).thenReturn(Optional.empty());
            when(answerImageRepository.countByAccountIdAndMedicalRecordIdIsNullAndQuestionId(
                    ACCOUNT_ID, "q-has-rash")).thenReturn(2L);

            AppException phase1Ex = assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .questionId("q-has-rash")
                            .attachmentId("12")
                            .build()));
            assertThat(phase1Ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_ATTACHMENT_LIMIT);

            MedicalRecord record = sampleRecord(RECORD_ID, PATIENT_PERSON_ID, "in_progress");
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
            when(answerImageRepository.findFirstByMedicalRecordIdAndQuestionIdAndAttachmentId(
                    RECORD_ID, "q-has-rash", ATTACHMENT_ID)).thenReturn(Optional.empty());
            when(answerImageRepository.countByMedicalRecordIdAndQuestionId(RECORD_ID, "q-has-rash"))
                    .thenReturn(2L);

            AppException phase2Ex = assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .medicalRecordId("10")
                            .questionId("q-has-rash")
                            .attachmentId("12")
                            .build()));
            assertThat(phase2Ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_ATTACHMENT_LIMIT);
        }

        @Test
        @DisplayName("[Unhappy Path] Throws 2003 when question disallows images and no option triggers upload")
        void linkAnswerImage_questionDisallowsImage_throws2003() {
            FormQuestion question = sampleQuestion("q-onset-date", "date", false, null);
            when(formQuestionRepository.findById("q-onset-date")).thenReturn(Optional.of(question));
            when(formQuestionOptionRepository.findByQuestionIdOrderByDisplayOrderAsc("q-onset-date"))
                    .thenReturn(List.of());

            AppException ex = assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .questionId("q-onset-date")
                            .attachmentId("12")
                            .build()));

            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);
        }

        @Test
        @DisplayName("[Unhappy Path] Enforces 9994 (not found), 1010 (closed record), and 1009 (ownership)")
        void linkAnswerImage_guardChecks_throwExpectedErrorCodes() {
            when(formQuestionRepository.findById("missing-q")).thenReturn(Optional.empty());
            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .questionId("missing-q").attachmentId("12").build())).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);

            FormQuestion question = sampleQuestion("q-has-rash", "radio", true, 2);
            when(formQuestionRepository.findById("q-has-rash")).thenReturn(Optional.of(question));
            when(attachmentRepository.findById(999L)).thenReturn(Optional.empty());
            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .questionId("q-has-rash").attachmentId("999").build())).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);

            // Draft attachment belonging to another account -> 1009
            Attachment foreignDraftAtt = sampleAttachment(15L, OTHER_ACCOUNT_ID, null);
            when(attachmentRepository.findById(15L)).thenReturn(Optional.of(foreignDraftAtt));
            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .questionId("q-has-rash").attachmentId("15").build())).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            // Record belonging to another patient -> 1009
            Attachment ownAtt = sampleAttachment(ATTACHMENT_ID, ACCOUNT_ID, null);
            MedicalRecord foreignRecord = sampleRecord(20L, OTHER_PERSON_ID, "pending");
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(ownAtt));
            when(medicalRecordRepository.findById(20L)).thenReturn(Optional.of(foreignRecord));
            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .medicalRecordId("20").questionId("q-has-rash").attachmentId("12").build())).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            // Closed record -> 1010
            MedicalRecord completedRecord = sampleRecord(30L, PATIENT_PERSON_ID, "completed");
            when(medicalRecordRepository.findById(30L)).thenReturn(Optional.of(completedRecord));
            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.linkAnswerImage(LinkAnswerImageRequest.builder()
                            .medicalRecordId("30").questionId("q-has-rash").attachmentId("12").build())).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_CONFLICT);
        }
    }

    @Nested
    @DisplayName("GET_ANSWER_IMAGES")
    class GetAnswerImagesTests {

        @Test
        @DisplayName("[Happy Path] Draft query (medicalRecordId == null) returns only caller's draft links")
        void getAnswerImages_draftMode_filtersByCurrentUserId() {
            AnswerImage link = AnswerImage.builder()
                    .answerImageId(1L)
                    .accountId(ACCOUNT_ID)
                    .questionId("q-has-rash")
                    .optionValue("yes")
                    .attachmentId(ATTACHMENT_ID)
                    .createdAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .build();
            Attachment att = sampleAttachment(ATTACHMENT_ID, ACCOUNT_ID, null);

            when(answerImageRepository.findByAccountIdAndMedicalRecordIdIsNullAndQuestionIdOrderByAnswerImageIdAsc(
                    ACCOUNT_ID, "q-has-rash")).thenReturn(List.of(link));
            when(attachmentRepository.findAllById(anyIterable())).thenReturn(List.of(att));
            when(storageService.resolvePublicUrl(any(), any(), any())).thenReturn(att.getUrl());

            List<AnswerImageLinkResponse> results = answerImageService.getAnswerImages(null, "q-has-rash");

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getMedicalRecordId()).isNull();
            assertThat(results.get(0).getAttachment().getId()).isEqualTo("12");
        }

        @Test
        @DisplayName("[Happy Path & Unhappy Path] Record query checks ownership for patient and allows doctor")
        void getAnswerImages_recordMode_enforcesOwnershipAndAllowsDoctor() {
            MedicalRecord foreignRecord = sampleRecord(99L, OTHER_PERSON_ID, "in_progress");
            when(medicalRecordRepository.findById(99L)).thenReturn(Optional.of(foreignRecord));

            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.getAnswerImages("99", null)).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            setSecurityUser(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");
            AnswerImage link = AnswerImage.builder()
                    .answerImageId(5L)
                    .medicalRecordId(99L)
                    .accountId(OTHER_ACCOUNT_ID)
                    .questionId("q-extra-photo")
                    .attachmentId(ATTACHMENT_ID)
                    .createdAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .build();
            Attachment att = sampleAttachment(ATTACHMENT_ID, OTHER_ACCOUNT_ID, 99L);

            when(answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(99L)).thenReturn(List.of(link));
            when(attachmentRepository.findAllById(anyIterable())).thenReturn(List.of(att));
            when(storageService.resolvePublicUrl(any(), any(), any())).thenReturn(att.getUrl());

            List<AnswerImageLinkResponse> doctorResults = answerImageService.getAnswerImages("99", null);
            assertThat(doctorResults).hasSize(1);
            assertThat(doctorResults.get(0).getMedicalRecordId()).isEqualTo("99");
        }
    }

    @Nested
    @DisplayName("UNLINK_ANSWER_IMAGE")
    class UnlinkAnswerImageTests {

        @Test
        @DisplayName("[Happy Path] Unlinks draft or record answer image WITHOUT deleting tepdinhkem or storage file")
        void unlinkAnswerImage_validOwner_deletesOnlyLink() {
            AnswerImage draftLink = AnswerImage.builder()
                    .answerImageId(55L)
                    .accountId(ACCOUNT_ID)
                    .questionId("q-has-rash")
                    .attachmentId(ATTACHMENT_ID)
                    .build();
            when(answerImageRepository.findById(55L)).thenReturn(Optional.of(draftLink));

            answerImageService.unlinkAnswerImage("55");

            verify(answerImageRepository).delete(draftLink);
            verifyNoInteractions(attachmentRepository, storageService);
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects foreign owner (1009), closed record (1010), and missing link (9994)")
        void unlinkAnswerImage_guardChecks_throwExpectedCodes() {
            when(answerImageRepository.findById(404L)).thenReturn(Optional.empty());
            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.unlinkAnswerImage("404")).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);

            AnswerImage foreignDraft = AnswerImage.builder()
                    .answerImageId(56L)
                    .accountId(OTHER_ACCOUNT_ID)
                    .questionId("q-has-rash")
                    .attachmentId(ATTACHMENT_ID)
                    .build();
            when(answerImageRepository.findById(56L)).thenReturn(Optional.of(foreignDraft));
            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.unlinkAnswerImage("56")).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            AnswerImage closedRecordLink = AnswerImage.builder()
                    .answerImageId(57L)
                    .medicalRecordId(RECORD_ID)
                    .accountId(ACCOUNT_ID)
                    .questionId("q-has-rash")
                    .attachmentId(ATTACHMENT_ID)
                    .build();
            when(answerImageRepository.findById(57L)).thenReturn(Optional.of(closedRecordLink));
            when(medicalRecordRepository.findById(RECORD_ID))
                    .thenReturn(Optional.of(sampleRecord(RECORD_ID, PATIENT_PERSON_ID, "completed")));

            assertThat(assertThrows(AppException.class, () ->
                    answerImageService.unlinkAnswerImage("57")).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_CONFLICT);
        }
    }
}
