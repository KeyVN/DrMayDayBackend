package com.example.drmayday.features.media.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.media.dto.AttachmentResponse;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.media.service.impl.AttachmentServiceImpl;
import com.example.drmayday.features.media.service.impl.AttachmentUrlSigner;
import com.example.drmayday.repository.AnswerImageRepository;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceImplTest {

    @Mock private AttachmentRepository attachmentRepository;
    @Mock private MedicalRecordRepository medicalRecordRepository;
    @Mock private LesionPhotoRepository lesionPhotoRepository;
    @Mock private AnswerImageRepository answerImageRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private StorageService storageService;
    @Mock private AttachmentUrlSigner attachmentUrlSigner;

    @InjectMocks
    private AttachmentServiceImpl attachmentService;

    private static final Long PATIENT_ID = 2L;
    private static final Long OTHER_PATIENT_ID = 99L;
    private static final Long RECORD_ID = 10L;

    @BeforeEach
    void setUp() {
        setSecurityUser(PATIENT_ID, "0912345678", "benh_nhan");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setSecurityUser(Long userId, String phone, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, phone, role);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void mockUserAccount(Long accountId, Long personId) {
        Person person = Person.builder().personId(personId).build();
        UserAccount account = UserAccount.builder().accountId(accountId).person(person).build();
        when(userAccountRepository.findById(accountId)).thenReturn(Optional.of(account));
    }

    // ==========================================
    // API 84: createAttachment
    // ==========================================


    @Nested
    @DisplayName("MEDIA_CREATE_ATTACHMENT")
    class Api_MEDIA_CREATE_ATTACHMENT_Tests {

        @Test
        @DisplayName("[Alternate Path] Exercises the attachment operation for different account and person IDs")
        void createAttachment_patientAccountMismatch_returnsCreated() {
            setSecurityUser(50L, "0912345678", "benh_nhan");
            mockUserAccount(50L, PATIENT_ID);

            byte[] content2Mb = jpegBytes(2 * 1024 * 1024);
            MockMultipartFile file = new MockMultipartFile("file", "skin_photo.jpg", "image/jpeg", content2Mb);
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));

            StorageService.StoredFile storedFile = new StorageService.StoredFile(
                    "skin_photo.jpg", "attachments/uuid.jpg",
                    "http://localhost:9000/drmayday/attachments/uuid.jpg",
                    "jpg", "IMAGE", content2Mb.length
            );
            when(storageService.store(file)).thenReturn(storedFile);
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> {
                Attachment a = inv.getArgument(0);
                assertEquals(50L, a.getAccountId());
                a.setAttachmentId(101L);
                return a;
            });

            AttachmentResponse response = attachmentService.createAttachment(file, "10", "Tổn thương da", "Ảnh sẩn phù");

            assertNotNull(response);
            assertEquals("101", response.getAttachmentId());
            assertEquals("10", response.getRecordId());
            assertEquals("skin_photo.jpg", response.getOriginalFileName());
            assertEquals("IMAGE", response.getMediaType());
            assertEquals(content2Mb.length, response.getSizeBytes());
        }

        @Test
        @DisplayName("[Alternate Path] Exercises the attachment operation for a staff account without a database record")
        void createAttachment_syntheticDoctorAccount_returnsCreated() {
            setSecurityUser(3L, "0912345679", "bac_si");
            when(userAccountRepository.findById(3L)).thenReturn(Optional.empty());

            byte[] pdfBytes = pdfBytes();
            MockMultipartFile file = new MockMultipartFile("file", "lab.pdf", "application/pdf", pdfBytes);
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));

            StorageService.StoredFile storedFile = new StorageService.StoredFile(
                    "lab.pdf", "attachments/lab.pdf",
                    "http://localhost:9000/drmayday/attachments/lab.pdf",
                    "pdf", "DOCUMENT", pdfBytes.length
            );
            when(storageService.store(file)).thenReturn(storedFile);
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> {
                Attachment a = inv.getArgument(0);
                assertNull(a.getAccountId());
                a.setAttachmentId(102L);
                return a;
            });

            AttachmentResponse response = attachmentService.createAttachment(file, "10", "Ket qua xet nghiem", null);
            assertEquals("102", response.getAttachmentId());
            assertEquals("DOCUMENT", response.getMediaType());
        }

        @Test
        @DisplayName("[Alternate Path] Exercises the attachment operation for the maximum file-size boundary")
        void createAttachment_exactSizeBoundary_returnsCreated() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            byte[] exact5Mb = pngBytes(5 * 1024 * 1024);
            MockMultipartFile file = new MockMultipartFile("file", "boundary.png", "image/png", exact5Mb);
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));

            when(storageService.store(file)).thenReturn(new StorageService.StoredFile(
                    "boundary.png", "attachments/b.png", "http://localhost:9000/drmayday/attachments/b.png",
                    "png", "IMAGE", exact5Mb.length
            ));
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> {
                Attachment a = inv.getArgument(0);
                a.setAttachmentId(103L);
                return a;
            });

            AttachmentResponse res = attachmentService.createAttachment(file, "10", "  ", null);
            assertEquals("103", res.getAttachmentId());
            assertNull(res.getPurposeCategory());
        }

        @Test
        @DisplayName("[Exception Path] Exercises the attachment operation for a database save failure")
        void createAttachment_databaseSaveFailure_cleansUpFile() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", jpegBytes(4));
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
            when(storageService.store(file)).thenReturn(new StorageService.StoredFile(
                    "test.jpg", "attachments/orphan.jpg", "http://localhost:9000/drmayday/attachments/orphan.jpg",
                    "jpg", "IMAGE", 2L
            ));
            when(attachmentRepository.saveAndFlush(any(Attachment.class)))
                    .thenThrow(new DataIntegrityViolationException("simulated db error"));

            assertThrows(DataIntegrityViolationException.class, () ->
                    attachmentService.createAttachment(file, "10", null, null));

            verify(storageService).delete("attachments/orphan.jpg");
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a missing or empty file")
        void createAttachment_missingOrEmptyFile_throwsValidationError() {
            MockMultipartFile emptyFile = new MockMultipartFile("file", "", "image/jpeg", new byte[0]);
            assertEquals(ErrorCode.IMAGE_FILE_REQUIRED, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(emptyFile, "10", null, null)).getErrorCode());
            assertEquals(ErrorCode.IMAGE_FILE_REQUIRED, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(null, "10", null, null)).getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for an oversized file")
        void createAttachment_oversizedFile_returnsPayloadTooLarge() {
            byte[] largeBytes = new byte[5 * 1024 * 1024 + 1];
            MockMultipartFile largeFile = new MockMultipartFile("file", "large.png", "image/png", largeBytes);

            AppException ex = assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(largeFile, "10", null, null));
            assertEquals(ErrorCode.FILE_SIZE_EXCEEDS_LIMIT, ex.getErrorCode());
            verifyNoInteractions(storageService);
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects disallowed extensions and forged magic bytes on createAttachment")
        void createAttachment_disallowedTypeOrForgedMagicBytes_throwsInvalidParameterValue() {
            MockMultipartFile htmlFile = new MockMultipartFile(
                    "file", "payload.html", "text/html", "<script>alert(1)</script>".getBytes());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(htmlFile, "10", null, null)).getErrorCode());

            MockMultipartFile svgFile = new MockMultipartFile(
                    "file", "payload.svg", "image/svg+xml", "<svg onload=alert(1)>".getBytes());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(svgFile, "10", null, null)).getErrorCode());

            MockMultipartFile forgedJpg = new MockMultipartFile(
                    "file", "evil.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(forgedJpg, "10", null, null)).getErrorCode());

            MockMultipartFile pdfAsPng = new MockMultipartFile(
                    "file", "doc.png", "image/png", pdfBytes());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(pdfAsPng, "10", null, null)).getErrorCode());

            verifyNoInteractions(storageService);
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for invalid parameters")
        void createAttachment_invalidParameters_throwsValidationError() {
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", jpegBytes(4));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(file, null, null, null)).getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(file, "  ", null, null)).getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(file, "abc", null, null)).getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(file, "0", null, null)).getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(file, "10", "x".repeat(101), null)).getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a missing or foreign record")
        void createAttachment_missingOrForeignRecord_throwsExpectedError() {
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", jpegBytes(4));

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.MEDICAL_RECORD_NOT_FOUND, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(file, "999", null, null)).getErrorCode());

            mockUserAccount(PATIENT_ID, PATIENT_ID);
            MedicalRecord otherRecord = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(OTHER_PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(otherRecord));
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    attachmentService.createAttachment(file, "10", null, null)).getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDIA_GET_ATTACHMENTS")
    class Api_MEDIA_GET_ATTACHMENTS_Tests {

        @Test
        @DisplayName("[Alternate Path] Exercises the attachments operation for owner and staff access")
        void getAttachments_ownerAndStaffAccess_returnsList() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));

            Attachment a1 = Attachment.builder().attachmentId(2L).medicalRecordId(RECORD_ID)
                    .originalFileName("img2.jpg").createdAt(OffsetDateTime.now()).build();
            Attachment a2 = Attachment.builder().attachmentId(1L).medicalRecordId(RECORD_ID)
                    .originalFileName("img1.jpg").createdAt(OffsetDateTime.now().minusMinutes(5)).build();
            when(attachmentRepository.findByMedicalRecordIdOrderByCreatedAtDescAttachmentIdDesc(RECORD_ID))
                    .thenReturn(List.of(a1, a2));

            List<AttachmentResponse> list = attachmentService.getAttachments("10");
            assertEquals(2, list.size());
            assertEquals("img2.jpg", list.get(0).getOriginalFileName());

            setSecurityUser(1L, "0900000001", "admin");
            when(userAccountRepository.findById(1L)).thenReturn(Optional.empty());
            assertEquals(2, attachmentService.getAttachments("10").size());
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachments operation for an invalid record")
        void getAttachments_invalidRecord_throwsExpectedError() {
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    attachmentService.getAttachments("")).getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.getAttachments("xyz")).getErrorCode());

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.MEDICAL_RECORD_NOT_FOUND, assertThrows(AppException.class, () ->
                    attachmentService.getAttachments("999")).getErrorCode());

            mockUserAccount(PATIENT_ID, PATIENT_ID);
            MedicalRecord otherRecord = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(OTHER_PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(otherRecord));
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    attachmentService.getAttachments("10")).getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDIA_DELETE_ATTACHMENT")
    class Api_MEDIA_DELETE_ATTACHMENT_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the attachment operation for an existing file")
        void deleteAttachment_existingFile_deletesInOrder() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            Attachment attachment = Attachment.builder().attachmentId(100L).medicalRecordId(RECORD_ID)
                    .storagePath("attachments/test.jpg").build();
            when(attachmentRepository.findById(100L)).thenReturn(Optional.of(attachment));
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
            when(lesionPhotoRepository.existsByAttachmentId(100L)).thenReturn(false);

            attachmentService.deleteAttachment("100");

            InOrder inOrder = inOrder(attachmentRepository, storageService);
            inOrder.verify(attachmentRepository).delete(attachment);
            inOrder.verify(attachmentRepository).flush();
            inOrder.verify(storageService).delete("attachments/test.jpg");
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a missing or invalid ID")
        void deleteAttachment_missingOrInvalidId_throwsExpectedError() {
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    attachmentService.deleteAttachment(" ")).getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.deleteAttachment("abc")).getErrorCode());

            when(attachmentRepository.findById(999L)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND, assertThrows(AppException.class, () ->
                    attachmentService.deleteAttachment("999")).getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a foreign record")
        void deleteAttachment_foreignRecord_throwsForbidden() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            Attachment attachment = Attachment.builder().attachmentId(100L).medicalRecordId(RECORD_ID).build();
            when(attachmentRepository.findById(100L)).thenReturn(Optional.of(attachment));
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(OTHER_PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));

            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    attachmentService.deleteAttachment("100")).getErrorCode());
            verifyNoInteractions(storageService);
        }

        @Test
        @DisplayName("[Exception Path] Exercises the attachment operation for a referenced file")
        void deleteAttachment_referencedFile_throwsConflict() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            Attachment attachment = Attachment.builder().attachmentId(100L).medicalRecordId(RECORD_ID)
                    .storagePath("attachments/used.jpg").build();
            when(attachmentRepository.findById(100L)).thenReturn(Optional.of(attachment));
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
            when(lesionPhotoRepository.existsByAttachmentId(100L)).thenReturn(true);

            assertEquals(ErrorCode.ATTACHMENT_IN_USE, assertThrows(AppException.class, () ->
                    attachmentService.deleteAttachment("100")).getErrorCode());
            verify(attachmentRepository, never()).delete(any());
            verify(storageService, never()).delete(any());

            when(lesionPhotoRepository.existsByAttachmentId(100L)).thenReturn(false);
            when(answerImageRepository.existsByAttachmentId(100L)).thenReturn(true);

            assertEquals(ErrorCode.ATTACHMENT_IN_USE, assertThrows(AppException.class, () ->
                    attachmentService.deleteAttachment("100")).getErrorCode());
            verify(attachmentRepository, never()).delete(any());
            verify(storageService, never()).delete(any());
        }

        @Test
        @DisplayName("[Exception Path] Exercises the attachment operation for a concurrent foreign-key failure")
        void deleteAttachment_concurrentForeignKeyFailure_mapsConflict() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            Attachment attachment = Attachment.builder().attachmentId(100L).medicalRecordId(RECORD_ID)
                    .storagePath("attachments/used.jpg").build();
            when(attachmentRepository.findById(100L)).thenReturn(Optional.of(attachment));
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
            when(lesionPhotoRepository.existsByAttachmentId(100L)).thenReturn(false);
            doThrow(new DataIntegrityViolationException("fk_anhtonthuong_tepdinhkem")).when(attachmentRepository).flush();

            assertEquals(ErrorCode.ATTACHMENT_IN_USE, assertThrows(AppException.class, () ->
                    attachmentService.deleteAttachment("100")).getErrorCode());
            verify(storageService, never()).delete(any());
        }
    }

    // ==========================================
    // SLIDE 8: image-attachments compat
    // ==========================================

    @Nested
    @DisplayName("SLIDE8_IMAGE_ATTACHMENT_UPLOAD")
    class Api_IMAGE_ATTACHMENT_UPLOAD_Tests {

        @Test
        @DisplayName("[Happy Path] Uploads image without medical_record_id and maps ImageAttachmentResponse")
        void createImageAttachment_withoutMedicalRecordId_returnsCreated() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            byte[] content2Mb = jpegBytes(2 * 1024 * 1024);
            MockMultipartFile file = new MockMultipartFile("file", "lesion.jpg", "image/jpeg", content2Mb);

            when(storageService.store(file)).thenReturn(new StorageService.StoredFile(
                    "lesion.jpg", "attachments/uuid.jpg",
                    "http://localhost:9000/drmayday/attachments/uuid.jpg",
                    "jpg", "IMAGE", content2Mb.length
            ));
            when(storageService.resolvePublicUrl(105L, "http://localhost:9000/drmayday/attachments/uuid.jpg", "attachments/uuid.jpg"))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/105/content");
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> {
                Attachment a = inv.getArgument(0);
                assertNull(a.getMedicalRecordId());
                assertEquals(PATIENT_ID, a.getAccountId());
                assertEquals("lesion", a.getPurposeCategory());
                assertEquals("Ảnh ban đầu", a.getFileDescription());
                a.setAttachmentId(105L);
                return a;
            });

            ImageAttachmentResponse response = attachmentService.createImageAttachment(
                    file, null, "q-1", null, "lesion", "Ảnh ban đầu");

            assertEquals("105", response.getId());
            assertEquals("105", response.getAttachmentId());
            assertEquals("http://localhost:8080/api/v1/image-attachments/105/content", response.getFileUrl());
            assertEquals("IMAGE", response.getMediaType());
            assertEquals("lesion", response.getCategory());
            assertEquals("Ảnh ban đầu", response.getDescription());
            assertEquals(content2Mb.length, response.getSizeBytes());
            assertEquals("image/jpeg", response.getMimeType());
            assertNotNull(response.getCreatedAt());
            verifyNoInteractions(medicalRecordRepository);
        }

        @Test
        @DisplayName("[Happy Path] Uploads image with medical_record_id and accepts 10MB boundary and HEIC/WEBP")
        void createImageAttachment_withRecordAnd10MbBoundary_returnsCreated() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            byte[] exact10Mb = webpBytes(10 * 1024 * 1024);
            MockMultipartFile webpFile = new MockMultipartFile("file", "boundary.webp", "image/webp", exact10Mb);
            MedicalRecord record = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));

            when(storageService.store(webpFile)).thenReturn(new StorageService.StoredFile(
                    "boundary.webp", "attachments/b.webp", "http://localhost:8080/api/v1/image-attachments/106/content",
                    "webp", "IMAGE", exact10Mb.length
            ));
            when(storageService.resolvePublicUrl(106L, "http://localhost:8080/api/v1/image-attachments/106/content", "attachments/b.webp"))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/106/content");
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> {
                Attachment a = inv.getArgument(0);
                assertEquals(RECORD_ID, a.getMedicalRecordId());
                assertNull(a.getPurposeCategory());
                a.setAttachmentId(106L);
                return a;
            });

            ImageAttachmentResponse res = attachmentService.createImageAttachment(
                    webpFile, "10", null, "image", "  ", null);
            assertEquals("106", res.getId());
            assertEquals("image", res.getMediaType());
            assertEquals("image/webp", res.getMimeType());
            assertNull(res.getCategory());

            MockMultipartFile heicOctet = new MockMultipartFile("file", "ios_photo.heic", "application/octet-stream", heicBytes());
            when(storageService.store(heicOctet)).thenReturn(new StorageService.StoredFile(
                    "ios_photo.heic", "attachments/h.heic", "/api/v1/image-attachments/107/content",
                    "heic", "IMAGE", heicBytes().length
            ));
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> {
                Attachment a = inv.getArgument(0);
                a.setAttachmentId(107L);
                return a;
            });
            ImageAttachmentResponse heicRes = attachmentService.createImageAttachment(
                    heicOctet, "", null, null, null, null);
            assertEquals("image/heic", heicRes.getMimeType());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects missing file, >10MB file, invalid MIME, and invalid record")
        void createImageAttachment_validationErrors_throwExpectedErrorCodes() {
            MockMultipartFile emptyFile = new MockMultipartFile("file", "", "image/jpeg", new byte[0]);
            assertEquals(ErrorCode.IMAGE_FILE_REQUIRED, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(emptyFile, null, null, null, null, null)).getErrorCode());

            byte[] over10Mb = new byte[10 * 1024 * 1024 + 1];
            MockMultipartFile oversized = new MockMultipartFile("file", "big.jpg", "image/jpeg", over10Mb);
            assertEquals(ErrorCode.FILE_SIZE_EXCEEDS_LIMIT, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(oversized, null, null, null, null, null)).getErrorCode());

            MockMultipartFile pdfFile = new MockMultipartFile("file", "lab.pdf", "application/pdf", new byte[]{1, 2});
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(pdfFile, null, null, null, null, null)).getErrorCode());

            MockMultipartFile svgFile = new MockMultipartFile("file", "xss.svg", "image/svg+xml", new byte[]{1, 2});
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(svgFile, null, null, null, null, null)).getErrorCode());

            MockMultipartFile spoofedPdf = new MockMultipartFile("file", "evil.pdf", "image/jpeg", new byte[]{1, 2});
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(spoofedPdf, null, null, null, null, null)).getErrorCode());

            MockMultipartFile validFile = new MockMultipartFile("file", "ok.png", "image/png", pngBytes(16));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(validFile, "abc", null, null, null, null)).getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(validFile, null, null, null, "x".repeat(101), null)).getErrorCode());

            MockMultipartFile forgedPng = new MockMultipartFile(
                    "file", "fake.png", "image/png", "<script>alert(1)</script>".getBytes());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(forgedPng, null, null, null, null, null)).getErrorCode());

            MockMultipartFile pdfDisguisedAsPng = new MockMultipartFile(
                    "file", "doc.png", "image/png", pdfBytes());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(pdfDisguisedAsPng, null, null, null, null, null)).getErrorCode());

            verifyNoInteractions(storageService);

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.MEDICAL_RECORD_NOT_FOUND, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(validFile, "999", null, null, null, null)).getErrorCode());

            mockUserAccount(PATIENT_ID, PATIENT_ID);
            MedicalRecord otherRecord = MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(OTHER_PATIENT_ID).build();
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(otherRecord));
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    attachmentService.createImageAttachment(validFile, "10", null, null, null, null)).getErrorCode());
        }

        @Test
        @DisplayName("[Exception Path] Cleans up physical file if DB save fails")
        void createImageAttachment_dbFailure_cleansUpStoredFile() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            MockMultipartFile file = new MockMultipartFile("file", "fail.jpg", "image/jpeg", jpegBytes(4));
            when(storageService.store(file)).thenReturn(new StorageService.StoredFile(
                    "fail.jpg", "attachments/orphan-img.jpg", "http://localhost:8080/api/v1/image-attachments/1/content",
                    "jpg", "IMAGE", 2L
            ));
            when(attachmentRepository.saveAndFlush(any(Attachment.class)))
                    .thenThrow(new DataIntegrityViolationException("simulated error"));

            assertThrows(DataIntegrityViolationException.class, () ->
                    attachmentService.createImageAttachment(file, null, null, null, null, null));
            verify(storageService).delete("attachments/orphan-img.jpg");
        }
    }

    @Nested
    @DisplayName("SLIDE8_IMAGE_ATTACHMENT_GET_DELETE_CONTENT")
    class Api_IMAGE_ATTACHMENT_GET_DELETE_CONTENT_Tests {

        @Test
        @DisplayName("[Happy Path] Gets attachment without medicalRecordId for owner and staff")
        void getImageAttachment_nullMedicalRecordId_allowsOwnerAndDoctor() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            Attachment attachment = Attachment.builder()
                    .attachmentId(55L)
                    .medicalRecordId(null)
                    .accountId(PATIENT_ID)
                    .storagePath("attachments/55.png")
                    .url("http://localhost:9000/drmayday/attachments/55.png")
                    .fileFormat("png")
                    .mediaType("IMAGE")
                    .sizeBytes(1024L)
                    .createdAt(OffsetDateTime.now())
                    .build();
            when(attachmentRepository.findById(55L)).thenReturn(Optional.of(attachment));
            when(storageService.resolvePublicUrl(55L, "http://localhost:9000/drmayday/attachments/55.png", "attachments/55.png"))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/55/content");

            ImageAttachmentResponse ownerRes = attachmentService.getImageAttachment("55");
            assertEquals("55", ownerRes.getId());
            assertEquals("http://localhost:8080/api/v1/image-attachments/55/content", ownerRes.getFileUrl());
            assertEquals("image/png", ownerRes.getMimeType());

            setSecurityUser(88L, "0900000088", "bac_si");
            when(userAccountRepository.findById(88L)).thenReturn(Optional.empty());
            ImageAttachmentResponse doctorRes = attachmentService.getImageAttachment("55");
            assertEquals("55", doctorRes.getId());
        }

        @Test
        @DisplayName("[Unhappy Path] Denies foreign patient access to unlinked attachment and returns 404 when missing")
        void getImageAttachment_foreignOrMissing_throwsExpectedError() {
            setSecurityUser(OTHER_PATIENT_ID, "0999999999", "benh_nhan");
            mockUserAccount(OTHER_PATIENT_ID, OTHER_PATIENT_ID);
            Attachment attachment = Attachment.builder()
                    .attachmentId(55L)
                    .medicalRecordId(null)
                    .accountId(PATIENT_ID)
                    .build();
            when(attachmentRepository.findById(55L)).thenReturn(Optional.of(attachment));

            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    attachmentService.getImageAttachment("55")).getErrorCode());

            when(attachmentRepository.findById(999L)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND, assertThrows(AppException.class, () ->
                    attachmentService.getImageAttachment("999")).getErrorCode());
        }

        @Test
        @DisplayName("[Happy & Unhappy Path] Deletes unlinked attachment only for owner and blocks foreign user")
        void deleteImageAttachment_nullMedicalRecordId_enforcesOwnership() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            Attachment attachment = Attachment.builder()
                    .attachmentId(77L)
                    .medicalRecordId(null)
                    .accountId(PATIENT_ID)
                    .storagePath("attachments/77.jpg")
                    .build();
            when(attachmentRepository.findById(77L)).thenReturn(Optional.of(attachment));
            when(lesionPhotoRepository.existsByAttachmentId(77L)).thenReturn(false);

            attachmentService.deleteImageAttachment("77");
            InOrder inOrder = inOrder(attachmentRepository, storageService);
            inOrder.verify(attachmentRepository).delete(attachment);
            inOrder.verify(attachmentRepository).flush();
            inOrder.verify(storageService).delete("attachments/77.jpg");

            setSecurityUser(OTHER_PATIENT_ID, "0999999999", "benh_nhan");
            mockUserAccount(OTHER_PATIENT_ID, OTHER_PATIENT_ID);
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    attachmentService.deleteImageAttachment("77")).getErrorCode());
            verifyNoMoreInteractions(storageService);
        }

        @Test
        @DisplayName("[Happy & Unhappy Path] Loads image content resource with MIME type and enforces ownership")
        void loadImageAttachmentContent_enforcesAccessAndReturnsResource() {
            mockUserAccount(PATIENT_ID, PATIENT_ID);
            Attachment attachment = Attachment.builder()
                    .attachmentId(88L)
                    .medicalRecordId(null)
                    .accountId(PATIENT_ID)
                    .originalFileName("urticaria.jpg")
                    .storagePath("attachments/88.jpg")
                    .fileFormat("jpg")
                    .build();
            Resource bytesResource = new ByteArrayResource(new byte[]{1, 2, 3});
            when(attachmentRepository.findById(88L)).thenReturn(Optional.of(attachment));
            when(storageService.loadAsResource("attachments/88.jpg")).thenReturn(bytesResource);

            AttachmentService.ImageContentResource content = attachmentService.loadImageAttachmentContent("88");
            assertSame(bytesResource, content.resource());
            assertEquals(MediaType.IMAGE_JPEG, content.contentType());
            assertEquals("urticaria.jpg", content.fileName());

            setSecurityUser(OTHER_PATIENT_ID, "0999999999", "benh_nhan");
            mockUserAccount(OTHER_PATIENT_ID, OTHER_PATIENT_ID);
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    attachmentService.loadImageAttachmentContent("88")).getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects unauthenticated (3003) and disallowed role (1009) before DB lookup")
        void loadImageAttachmentContent_checksAuthAndRoleBeforeQueryingDb() {
            SecurityContextHolder.clearContext();
            assertEquals(ErrorCode.USER_NOT_AUTHENTICATED, assertThrows(AppException.class, () ->
                    attachmentService.loadImageAttachmentContent("88")).getErrorCode());

            setSecurityUser(77L, "0900000077", "dieu_duong");
            assertEquals(ErrorCode.SLIDE_FORBIDDEN, assertThrows(AppException.class, () ->
                    attachmentService.loadImageAttachmentContent("88")).getErrorCode());

            verifyNoInteractions(attachmentRepository, storageService);
        }

        @Test
        @DisplayName("[Happy & Unhappy Path] Loads signed image content without auth and verifies signature before DB query")
        void loadSignedImageAttachmentContent_verifiesSignatureBeforeDbAndStreamsResource() {
            SecurityContextHolder.clearContext();
            Attachment attachment = Attachment.builder()
                    .attachmentId(88L)
                    .medicalRecordId(RECORD_ID)
                    .originalFileName("signed.jpg")
                    .storagePath("attachments/88.jpg")
                    .fileFormat("jpg")
                    .build();
            Resource bytesResource = new ByteArrayResource(new byte[]{4, 5, 6});
            when(attachmentRepository.findById(88L)).thenReturn(Optional.of(attachment));
            when(storageService.loadAsResource("attachments/88.jpg")).thenReturn(bytesResource);

            AttachmentService.ImageContentResource content =
                    attachmentService.loadSignedImageAttachmentContent("88", 1800000000L, "valid-sig");
            assertSame(bytesResource, content.resource());
            assertEquals(MediaType.IMAGE_JPEG, content.contentType());
            assertEquals("signed.jpg", content.fileName());

            InOrder inOrder = inOrder(attachmentUrlSigner, attachmentRepository, storageService);
            inOrder.verify(attachmentUrlSigner).verify(88L, 1800000000L, "valid-sig");
            inOrder.verify(attachmentRepository).findById(88L);
            inOrder.verify(storageService).loadAsResource("attachments/88.jpg");

            reset(attachmentRepository, storageService);
            doThrow(new AppException(ErrorCode.TOKEN_INVALID, "Chữ ký URL đính kèm không hợp lệ"))
                    .when(attachmentUrlSigner).verify(88L, 1800000000L, "bad-sig");
            assertEquals(ErrorCode.TOKEN_INVALID, assertThrows(AppException.class, () ->
                    attachmentService.loadSignedImageAttachmentContent("88", 1800000000L, "bad-sig")).getErrorCode());
            verifyNoInteractions(attachmentRepository, storageService);

            doThrow(new AppException(ErrorCode.TOKEN_EXPIRED, "URL đính kèm đã hết hạn"))
                    .when(attachmentUrlSigner).verify(88L, 1000L, "expired-sig");
            assertEquals(ErrorCode.TOKEN_EXPIRED, assertThrows(AppException.class, () ->
                    attachmentService.loadSignedImageAttachmentContent("88", 1000L, "expired-sig")).getErrorCode());
            verifyNoInteractions(attachmentRepository, storageService);
        }

        @Test
        @DisplayName("[Exception Path] Throws 500 when signed content is requested without AttachmentUrlSigner bean")
        void loadSignedImageAttachmentContent_missingSigner_throwsInternalServerError() {
            AttachmentServiceImpl serviceWithoutSigner = new AttachmentServiceImpl(
                    attachmentRepository, medicalRecordRepository, lesionPhotoRepository,
                    userAccountRepository, storageService);

            assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, assertThrows(AppException.class, () ->
                    serviceWithoutSigner.loadSignedImageAttachmentContent("88", 1800000000L, "sig")).getErrorCode());
            verifyNoInteractions(attachmentRepository, storageService);
        }
    }

    private static byte[] jpegBytes(int size) {
        byte[] data = new byte[Math.max(size, 4)];
        data[0] = (byte) 0xFF;
        data[1] = (byte) 0xD8;
        data[2] = (byte) 0xFF;
        data[3] = (byte) 0xE0;
        return data;
    }

    private static byte[] pngBytes(int size) {
        byte[] data = new byte[Math.max(size, 8)];
        byte[] sig = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        System.arraycopy(sig, 0, data, 0, sig.length);
        return data;
    }

    private static byte[] webpBytes(int size) {
        byte[] data = new byte[Math.max(size, 12)];
        data[0] = 'R';
        data[1] = 'I';
        data[2] = 'F';
        data[3] = 'F';
        data[8] = 'W';
        data[9] = 'E';
        data[10] = 'B';
        data[11] = 'P';
        return data;
    }

    private static byte[] heicBytes() {
        byte[] data = new byte[16];
        data[4] = 'f';
        data[5] = 't';
        data[6] = 'y';
        data[7] = 'p';
        data[8] = 'h';
        data[9] = 'e';
        data[10] = 'i';
        data[11] = 'c';
        return data;
    }

    private static byte[] pdfBytes() {
        return new byte[]{'%', 'P', 'D', 'F', '-', '1', '.', '4'};
    }

}
