package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.media.dto.AttachmentResponse;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.media.service.AttachmentService;
import com.example.drmayday.features.media.service.StorageService;
import com.example.drmayday.repository.AnswerImageRepository;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AttachmentServiceImpl implements AttachmentService {

    static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    static final long MAX_IMAGE_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_PURPOSE_LENGTH = 100;
    private static final int MAX_MEDIA_TYPE_LENGTH = 50;
    private static final Set<String> ALLOWED_IMAGE_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "image/heic", "image/heif"
    );
    private static final Set<String> ALLOWED_IMAGE_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp", "heic", "heif"
    );
    private static final Set<String> ALLOWED_ATTACHMENT_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "image/heic", "image/heif", "image/gif",
            "application/pdf"
    );
    private static final Set<String> ALLOWED_ATTACHMENT_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "pdf"
    );
    private static final Set<String> HEIF_BRANDS = Set.of(
            "heic", "heix", "hevc", "hevx", "mif1", "msf1", "heif", "heis", "heim", "hevs", "hevm"
    );

    private final AttachmentRepository attachmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final LesionPhotoRepository lesionPhotoRepository;
    private final AnswerImageRepository answerImageRepository;
    private final UserAccountRepository userAccountRepository;
    private final StorageService storageService;
    private final AttachmentUrlSigner attachmentUrlSigner;

    public AttachmentServiceImpl(AttachmentRepository attachmentRepository,
                                 MedicalRecordRepository medicalRecordRepository,
                                 LesionPhotoRepository lesionPhotoRepository,
                                 UserAccountRepository userAccountRepository,
                                 StorageService storageService) {
        this(attachmentRepository, medicalRecordRepository, lesionPhotoRepository,
                null, userAccountRepository, storageService, null);
    }

    public AttachmentServiceImpl(AttachmentRepository attachmentRepository,
                                 MedicalRecordRepository medicalRecordRepository,
                                 LesionPhotoRepository lesionPhotoRepository,
                                 UserAccountRepository userAccountRepository,
                                 StorageService storageService,
                                 AttachmentUrlSigner attachmentUrlSigner) {
        this(attachmentRepository, medicalRecordRepository, lesionPhotoRepository,
                null, userAccountRepository, storageService, attachmentUrlSigner);
    }

    @Autowired
    public AttachmentServiceImpl(AttachmentRepository attachmentRepository,
                                 MedicalRecordRepository medicalRecordRepository,
                                 LesionPhotoRepository lesionPhotoRepository,
                                 AnswerImageRepository answerImageRepository,
                                 UserAccountRepository userAccountRepository,
                                 StorageService storageService,
                                 AttachmentUrlSigner attachmentUrlSigner) {
        this.attachmentRepository = attachmentRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.lesionPhotoRepository = lesionPhotoRepository;
        this.answerImageRepository = answerImageRepository;
        this.userAccountRepository = userAccountRepository;
        this.storageService = storageService;
        this.attachmentUrlSigner = attachmentUrlSigner;
    }

    @Override
    @Transactional
    public AttachmentResponse createAttachment(MultipartFile file,
                                               String recordIdStr,
                                               String phanLoaiMucDich,
                                               String moTaTep) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.IMAGE_FILE_REQUIRED, "Tệp hình ảnh là bắt buộc");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new AppException(ErrorCode.FILE_SIZE_EXCEEDS_LIMIT, "Dung lượng tệp vượt quá giới hạn 5MB");
        }
        validateAttachmentFormat(file);
        validateMagicBytes(file, true);

        Long recordId = parsePositiveId(recordIdStr, "record_id");
        String purpose = normalizeOptionalString(phanLoaiMucDich, MAX_PURPOSE_LENGTH, "phan_loai_muc_dich");

        MedicalRecord record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + recordId));

        UserAccount callerAccount = resolveCallerAccount();
        checkRecordAccess(record, callerAccount);

        Attachment saved = persistAttachment(file, recordId, callerAccount, null, purpose, moTaTep);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttachmentResponse> getAttachments(String recordIdStr) {
        Long recordId = parsePositiveId(recordIdStr, "record_id");

        MedicalRecord record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + recordId));

        UserAccount callerAccount = resolveCallerAccount();
        checkRecordAccess(record, callerAccount);

        return attachmentRepository.findByMedicalRecordIdOrderByCreatedAtDescAttachmentIdDesc(recordId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    public void deleteAttachment(String attachmentIdStr) {
        Attachment attachment = findAuthorizedAttachment(attachmentIdStr);
        Long attachmentId = attachment.getAttachmentId();

        if (lesionPhotoRepository.existsByAttachmentId(attachmentId)) {
            throw new AppException(ErrorCode.ATTACHMENT_IN_USE,
                    "Tệp đính kèm đang được sử dụng bởi ảnh tổn thương");
        }
        if (answerImageRepository != null && answerImageRepository.existsByAttachmentId(attachmentId)) {
            throw new AppException(ErrorCode.ATTACHMENT_IN_USE,
                    "Tệp đính kèm đang được sử dụng trong câu trả lời hồ sơ");
        }

        String storagePath = attachment.getStoragePath();
        try {
            attachmentRepository.delete(attachment);
            attachmentRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new AppException(ErrorCode.ATTACHMENT_IN_USE,
                    "Tệp đính kèm đang được sử dụng bởi ảnh tổn thương");
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    storageService.delete(storagePath);
                }
            });
        } else {
            storageService.delete(storagePath);
        }
    }

    @Override
    @Transactional
    public ImageAttachmentResponse createImageAttachment(MultipartFile file,
                                                         String medicalRecordIdStr,
                                                         String questionId,
                                                         String mediaType,
                                                         String category,
                                                         String description) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.IMAGE_FILE_REQUIRED, "Tệp hình ảnh là bắt buộc");
        }
        if (file.getSize() > MAX_IMAGE_FILE_SIZE_BYTES) {
            throw new AppException(ErrorCode.FILE_SIZE_EXCEEDS_LIMIT, "Dung lượng tệp vượt quá giới hạn 10MB");
        }
        validateImageFormat(file);
        validateMagicBytes(file, false);

        Long medicalRecordId = (medicalRecordIdStr != null && !medicalRecordIdStr.isBlank())
                ? parsePositiveId(medicalRecordIdStr, "medical_record_id")
                : null;
        String normalizedCategory = normalizeOptionalString(category, MAX_PURPOSE_LENGTH, "category");
        String normalizedMediaType = normalizeOptionalString(mediaType, MAX_MEDIA_TYPE_LENGTH, "media_type");
        String normalizedDescription = (description != null && !description.isBlank())
                ? description.trim()
                : null;

        MedicalRecord record = null;
        if (medicalRecordId != null) {
            record = medicalRecordRepository.findById(medicalRecordId)
                    .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án: " + medicalRecordId));
        }

        UserAccount callerAccount = resolveCallerAccount();
        if (record != null) {
            checkRecordAccess(record, callerAccount);
        }

        Attachment saved = persistAttachment(
                file, medicalRecordId, callerAccount, normalizedMediaType, normalizedCategory, normalizedDescription);
        return mapToImageResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ImageAttachmentResponse getImageAttachment(String attachmentIdStr) {
        Attachment attachment = findAuthorizedAttachment(attachmentIdStr);
        return mapToImageResponse(attachment);
    }

    @Override
    @Transactional
    public void deleteImageAttachment(String attachmentIdStr) {
        deleteAttachment(attachmentIdStr);
    }

    @Override
    @Transactional(readOnly = true)
    public ImageContentResource loadImageAttachmentContent(String attachmentIdStr) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        if (currentUserId == null) {
            throw new AppException(ErrorCode.USER_NOT_AUTHENTICATED);
        }
        if (!hasAttachmentContentReadRole()) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN);
        }
        Attachment attachment = findAuthorizedAttachment(attachmentIdStr);
        return toImageContentResource(attachment);
    }

    @Override
    @Transactional(readOnly = true)
    public ImageContentResource loadSignedImageAttachmentContent(String attachmentIdStr, Long exp, String sig) {
        Long attachmentId = parsePositiveId(attachmentIdStr, "attachment_id");
        if (attachmentUrlSigner == null) {
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR,
                    "Dịch vụ ký URL đính kèm chưa được cấu hình");
        }
        attachmentUrlSigner.verify(attachmentId, exp, sig);
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new AppException(ErrorCode.ATTACHMENT_NOT_FOUND,
                        "Không tìm thấy tệp đính kèm: " + attachmentId));
        return toImageContentResource(attachment);
    }

    private ImageContentResource toImageContentResource(Attachment attachment) {
        Resource resource = storageService.loadAsResource(attachment.getStoragePath());
        MediaType contentType = parseMediaTypeSafely(resolveMimeType(attachment));
        String rawName = attachment.getOriginalFileName();
        String safeFileName = (rawName != null && !rawName.isBlank())
                ? rawName.replaceAll("[\\r\\n\\x00]", "")
                : ("attachment-" + attachment.getAttachmentId());
        return new ImageContentResource(resource, contentType, safeFileName);
    }

    private boolean hasAttachmentContentReadRole() {
        return SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN")
                || SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("ADMIN") || SecurityUtils.hasRole("QUAN_TRI");
    }

    private Attachment persistAttachment(MultipartFile file,
                                         Long medicalRecordId,
                                         UserAccount callerAccount,
                                         String mediaTypeOverride,
                                         String purposeCategory,
                                         String description) {
        StorageService.StoredFile storedFile = storageService.store(file);
        boolean rollbackHookRegistered = false;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                        storageService.delete(storedFile.storagePath());
                    }
                }
            });
            rollbackHookRegistered = true;
        }
        OffsetDateTime now = OffsetDateTime.now();
        String resolvedMediaType = (mediaTypeOverride != null && !mediaTypeOverride.isBlank())
                ? mediaTypeOverride
                : storedFile.mediaType();

        try {
            Attachment attachment = Attachment.builder()
                    .medicalRecordId(medicalRecordId)
                    // Nullable FK ON DELETE SET NULL: only link an existing taikhoan row
                    .accountId(callerAccount != null ? callerAccount.getAccountId() : null)
                    .originalFileName(storedFile.sanitizedOriginalName())
                    .storagePath(storedFile.storagePath())
                    .url(storedFile.url())
                    .fileFormat(storedFile.format())
                    .mediaType(resolvedMediaType)
                    .sizeBytes(storedFile.size())
                    .purposeCategory(purposeCategory)
                    .fileDescription(description)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();

            return attachmentRepository.saveAndFlush(attachment);
        } catch (RuntimeException ex) {
            if (!rollbackHookRegistered) {
                storageService.delete(storedFile.storagePath());
            }
            throw ex;
        }
    }

    private Attachment findAuthorizedAttachment(String attachmentIdStr) {
        Long attachmentId = parsePositiveId(attachmentIdStr, "attachment_id");
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new AppException(ErrorCode.ATTACHMENT_NOT_FOUND,
                        "Không tìm thấy tệp đính kèm: " + attachmentId));

        MedicalRecord record = null;
        if (attachment.getMedicalRecordId() != null) {
            record = medicalRecordRepository.findById(attachment.getMedicalRecordId())
                    .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án gắn với tệp"));
        }

        UserAccount callerAccount = resolveCallerAccount();
        if (record != null) {
            checkRecordAccess(record, callerAccount);
        } else {
            checkUnlinkedAttachmentAccess(attachment, callerAccount);
        }
        return attachment;
    }

    private void validateImageFormat(MultipartFile file) {
        String normalizedMime = normalizeMimeType(file.getContentType());
        String extension = extractLowerExtension(file.getOriginalFilename());

        if (normalizedMime != null && !"application/octet-stream".equals(normalizedMime)) {
            if (!ALLOWED_IMAGE_MIME_TYPES.contains(normalizedMime)
                    || (!extension.isEmpty() && !ALLOWED_IMAGE_EXTENSIONS.contains(extension))) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        "Định dạng tệp không hợp lệ. Chỉ chấp nhận ảnh JPEG, PNG, WEBP hoặc HEIC");
            }
            return;
        }

        if (!ALLOWED_IMAGE_EXTENSIONS.contains(extension)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Định dạng tệp không hợp lệ. Chỉ chấp nhận ảnh JPEG, PNG, WEBP hoặc HEIC");
        }
    }

    private void validateAttachmentFormat(MultipartFile file) {
        String normalizedMime = normalizeMimeType(file.getContentType());
        String extension = extractLowerExtension(file.getOriginalFilename());

        if (normalizedMime != null && !"application/octet-stream".equals(normalizedMime)) {
            if (!ALLOWED_ATTACHMENT_MIME_TYPES.contains(normalizedMime)
                    || (!extension.isEmpty() && !ALLOWED_ATTACHMENT_EXTENSIONS.contains(extension))) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        "Định dạng tệp không hợp lệ. Chỉ chấp nhận ảnh (JPEG, PNG, WEBP, HEIC, GIF) hoặc PDF");
            }
            return;
        }

        if (!ALLOWED_ATTACHMENT_EXTENSIONS.contains(extension)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Định dạng tệp không hợp lệ. Chỉ chấp nhận ảnh (JPEG, PNG, WEBP, HEIC, GIF) hoặc PDF");
        }
    }

    private void validateMagicBytes(MultipartFile file, boolean allowPdf) {
        byte[] header = new byte[16];
        int bytesRead;
        try (InputStream is = file.getInputStream()) {
            bytesRead = is.readNBytes(header, 0, header.length);
        } catch (IOException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Không thể đọc nội dung tệp tải lên");
        }

        DetectedFormat detected = detectMagicFormat(header, bytesRead);
        if (detected == null || (detected == DetectedFormat.PDF && !allowPdf)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Nội dung tệp không hợp lệ hoặc không khớp định dạng");
        }

        String extension = extractLowerExtension(file.getOriginalFilename());
        if (!extension.isEmpty() && !detected.matchesExtension(extension)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Nội dung tệp không khớp với phần mở rộng của tệp");
        }

        String normalizedMime = normalizeMimeType(file.getContentType());
        if (normalizedMime != null && !"application/octet-stream".equals(normalizedMime)
                && !detected.matchesMime(normalizedMime)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Nội dung tệp không khớp với loại MIME khai báo");
        }
    }

    private static DetectedFormat detectMagicFormat(byte[] b, int len) {
        if (len >= 3 && b[0] == (byte) 0xFF && b[1] == (byte) 0xD8 && b[2] == (byte) 0xFF) {
            return DetectedFormat.JPEG;
        }
        if (len >= 8
                && b[0] == (byte) 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return DetectedFormat.PNG;
        }
        if (len >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return DetectedFormat.WEBP;
        }
        if (len >= 6) {
            String gifHeader = new String(b, 0, 6, StandardCharsets.US_ASCII);
            if ("GIF87a".equals(gifHeader) || "GIF89a".equals(gifHeader)) {
                return DetectedFormat.GIF;
            }
        }
        if (len >= 12 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') {
            String brand = new String(b, 8, 4, StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT);
            if (HEIF_BRANDS.contains(brand)) {
                return DetectedFormat.HEIF;
            }
        }
        if (len >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') {
            return DetectedFormat.PDF;
        }
        return null;
    }

    private enum DetectedFormat {
        JPEG(Set.of("jpg", "jpeg"), Set.of("image/jpeg", "image/jpg")),
        PNG(Set.of("png"), Set.of("image/png")),
        WEBP(Set.of("webp"), Set.of("image/webp")),
        GIF(Set.of("gif"), Set.of("image/gif")),
        HEIF(Set.of("heic", "heif"), Set.of("image/heic", "image/heif")),
        PDF(Set.of("pdf"), Set.of("application/pdf"));

        private final Set<String> extensions;
        private final Set<String> mimeTypes;

        DetectedFormat(Set<String> extensions, Set<String> mimeTypes) {
            this.extensions = extensions;
            this.mimeTypes = mimeTypes;
        }

        boolean matchesExtension(String extension) {
            return extensions.contains(extension);
        }

        boolean matchesMime(String mimeType) {
            return mimeTypes.contains(mimeType);
        }
    }

    private String normalizeMimeType(String rawContentType) {
        if (rawContentType == null || rawContentType.isBlank()) {
            return null;
        }
        String lower = rawContentType.trim().toLowerCase(Locale.ROOT);
        int paramIdx = lower.indexOf(';');
        if (paramIdx >= 0) {
            lower = lower.substring(0, paramIdx).trim();
        }
        return lower.isEmpty() ? null : lower;
    }

    private String extractLowerExtension(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "";
        }
        String normalized = originalFilename.replace('\\', '/');
        String baseName = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        int dotIdx = baseName.lastIndexOf('.');
        if (dotIdx < 0 || dotIdx >= baseName.length() - 1) {
            return "";
        }
        return baseName.substring(dotIdx + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private Long parsePositiveId(String rawId, String paramName) {
        if (rawId == null || rawId.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu tham số bắt buộc: " + paramName);
        }
        try {
            long id = Long.parseLong(rawId.trim());
            if (id <= 0) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, paramName + " phải lớn hơn 0");
            }
            return id;
        } catch (NumberFormatException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, paramName + " không hợp lệ: " + rawId);
        }
    }

    private String normalizeOptionalString(String value, int maxLength, String fieldName) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    fieldName + " không được vượt quá " + maxLength + " ký tự");
        }
        return trimmed;
    }

    private UserAccount resolveCallerAccount() {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return userAccountRepository.findById(currentUserId).orElse(null);
    }

    private boolean isPrivilegedCaller() {
        return SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("ADMIN") || SecurityUtils.hasRole("QUAN_TRI");
    }

    private void checkRecordAccess(MedicalRecord record, UserAccount callerAccount) {
        if (isPrivilegedCaller()) {
            return;
        }

        Long callerPatientId = (callerAccount != null && callerAccount.getPerson() != null)
                ? callerAccount.getPerson().getPersonId()
                : SecurityUtils.getCurrentPersonId();

        if (!record.getPatientId().equals(callerPatientId)) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    "Không thể truy cập dữ liệu của người dùng khác");
        }
    }

    private void checkUnlinkedAttachmentAccess(Attachment attachment, UserAccount callerAccount) {
        if (isPrivilegedCaller()) {
            return;
        }
        Long callerAccountId = callerAccount != null
                ? callerAccount.getAccountId()
                : SecurityUtils.getCurrentUserId();
        if (attachment.getAccountId() == null || !attachment.getAccountId().equals(callerAccountId)) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    "Không thể truy cập dữ liệu của người dùng khác");
        }
    }

    private AttachmentResponse mapToResponse(Attachment entity) {
        return AttachmentResponse.builder()
                .attachmentId(String.valueOf(entity.getAttachmentId()))
                .recordId(entity.getMedicalRecordId() != null ? String.valueOf(entity.getMedicalRecordId()) : null)
                .originalFileName(entity.getOriginalFileName())
                .url(entity.getUrl())
                .fileFormat(entity.getFileFormat())
                .mediaType(entity.getMediaType())
                .sizeBytes(entity.getSizeBytes())
                .purposeCategory(entity.getPurposeCategory())
                .fileDescription(entity.getFileDescription())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ImageAttachmentResponse mapToImageResponse(Attachment entity) {
        String idStr = String.valueOf(entity.getAttachmentId());
        String resolvedUrl = storageService.resolvePublicUrl(
                entity.getAttachmentId(), entity.getUrl(), entity.getStoragePath());
        String fileUrl = (resolvedUrl != null && !resolvedUrl.isBlank()) ? resolvedUrl : entity.getUrl();

        return ImageAttachmentResponse.builder()
                .id(idStr)
                .attachmentId(idStr)
                .fileUrl(fileUrl)
                .mediaType(entity.getMediaType())
                .category(entity.getPurposeCategory())
                .description(entity.getFileDescription())
                .sizeBytes(entity.getSizeBytes())
                .mimeType(resolveMimeType(entity))
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private String resolveMimeType(Attachment entity) {
        String format = entity.getFileFormat();
        if (format == null || format.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        String normalized = format.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("/")) {
            return normalized;
        }
        return switch (normalized) {
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG_VALUE;
            case "png" -> MediaType.IMAGE_PNG_VALUE;
            case "webp" -> "image/webp";
            case "heic" -> "image/heic";
            case "heif" -> "image/heif";
            case "gif" -> MediaType.IMAGE_GIF_VALUE;
            case "pdf" -> MediaType.APPLICATION_PDF_VALUE;
            default -> MediaType.APPLICATION_OCTET_STREAM_VALUE;
        };
    }

    private MediaType parseMediaTypeSafely(String mimeType) {
        try {
            return MediaType.parseMediaType(mimeType);
        } catch (InvalidMediaTypeException ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
