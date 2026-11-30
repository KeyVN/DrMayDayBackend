package com.example.drmayday.features.template.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.AnswerImage;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.FormQuestion;
import com.example.drmayday.entity.FormQuestionOption;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.media.service.StorageService;
import com.example.drmayday.features.template.dto.AnswerImageLinkResponse;
import com.example.drmayday.features.template.dto.LinkAnswerImageRequest;
import com.example.drmayday.features.template.service.AnswerImageService;
import com.example.drmayday.repository.AnswerImageRepository;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.FormQuestionOptionRepository;
import com.example.drmayday.repository.FormQuestionRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AnswerImageServiceImpl implements AnswerImageService {

    private static final int MAX_OPTION_VALUE_LENGTH = 150;

    private final AnswerImageRepository answerImageRepository;
    private final FormQuestionRepository formQuestionRepository;
    private final FormQuestionOptionRepository formQuestionOptionRepository;
    private final AttachmentRepository attachmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final StorageService storageService;

    public AnswerImageServiceImpl(AnswerImageRepository answerImageRepository,
                                  FormQuestionRepository formQuestionRepository,
                                  FormQuestionOptionRepository formQuestionOptionRepository,
                                  AttachmentRepository attachmentRepository,
                                  MedicalRecordRepository medicalRecordRepository,
                                  StorageService storageService) {
        this.answerImageRepository = answerImageRepository;
        this.formQuestionRepository = formQuestionRepository;
        this.formQuestionOptionRepository = formQuestionOptionRepository;
        this.attachmentRepository = attachmentRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.storageService = storageService;
    }

    @Override
    @Transactional
    public AnswerImageLinkResponse linkAnswerImage(LinkAnswerImageRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu thông tin liên kết ảnh");
        }

        String questionId = requireNonBlank(request.getQuestionId(), "question_id");
        Long attachmentId = parsePositiveId(requireNonBlank(request.getAttachmentId(), "attachment_id"), "attachment_id");
        Long medicalRecordId = parseOptionalPositiveId(request.getMedicalRecordId(), "medical_record_id");
        String optionValue = normalizeOptionalString(request.getOptionValue(), MAX_OPTION_VALUE_LENGTH, "option_value");

        FormQuestion question = formQuestionRepository.findById(questionId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy câu hỏi: " + questionId));

        if (!isImageUploadAllowed(question)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Câu hỏi này không cho phép đính kèm hình ảnh");
        }

        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy tệp đính kèm: " + attachmentId));

        Long currentUserId = SecurityUtils.getCurrentUserId();
        Long currentPersonId = SecurityUtils.getCurrentPersonId();
        boolean isPrivileged = isPrivilegedCaller();

        if (medicalRecordId != null) {
            MedicalRecord record = medicalRecordRepository.findById(medicalRecordId)
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án: " + medicalRecordId));

            if (!isPrivileged && !record.getPatientId().equals(currentPersonId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền liên kết ảnh cho hồ sơ bệnh án của người khác");
            }
            if (!isPrivileged && !canCallerUseAttachmentForRecord(attachment, medicalRecordId, currentUserId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền sử dụng tệp đính kèm của tài khoản khác");
            }
            if (isClosedRecord(record)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT,
                        "Hồ sơ bệnh án đã đóng, không thể liên kết thêm ảnh");
            }
        } else {
            if (!isPrivileged && (attachment.getAccountId() == null || !attachment.getAccountId().equals(currentUserId))) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền liên kết tệp đính kèm nháp của tài khoản khác");
            }
        }

        Optional<AnswerImage> existing = medicalRecordId != null
                ? answerImageRepository.findFirstByMedicalRecordIdAndQuestionIdAndAttachmentId(
                        medicalRecordId, questionId, attachmentId)
                : answerImageRepository.findFirstByAccountIdAndMedicalRecordIdIsNullAndQuestionIdAndAttachmentId(
                        currentUserId, questionId, attachmentId);

        if (existing.isPresent()) {
            return toResponse(existing.get(), attachment);
        }

        if (question.getMaxImages() != null) {
            long currentCount = medicalRecordId != null
                    ? answerImageRepository.countByMedicalRecordIdAndQuestionId(medicalRecordId, questionId)
                    : answerImageRepository.countByAccountIdAndMedicalRecordIdIsNullAndQuestionId(
                            currentUserId, questionId);
            if (currentCount >= question.getMaxImages()) {
                throw new AppException(ErrorCode.SLIDE_ATTACHMENT_LIMIT,
                        "Vượt quá số lượng ảnh tối đa (" + question.getMaxImages() + ") cho câu hỏi này");
            }
        }

        AnswerImage saved = answerImageRepository.saveAndFlush(AnswerImage.builder()
                .medicalRecordId(medicalRecordId)
                .accountId(currentUserId)
                .questionId(questionId)
                .optionValue(optionValue)
                .attachmentId(attachmentId)
                .createdAt(OffsetDateTime.now())
                .build());

        return toResponse(saved, attachment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnswerImageLinkResponse> getAnswerImages(String medicalRecordIdStr, String questionIdStr) {
        Long medicalRecordId = parseOptionalPositiveId(medicalRecordIdStr, "medical_record_id");
        String questionId = (questionIdStr != null && !questionIdStr.isBlank()) ? questionIdStr.trim() : null;

        List<AnswerImage> links;
        if (medicalRecordId != null) {
            MedicalRecord record = medicalRecordRepository.findById(medicalRecordId)
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án: " + medicalRecordId));
            if (!isPrivilegedCaller() && !record.getPatientId().equals(SecurityUtils.getCurrentPersonId())) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền xem ảnh câu trả lời của hồ sơ khác");
            }
            links = questionId != null
                    ? answerImageRepository.findByMedicalRecordIdAndQuestionIdOrderByAnswerImageIdAsc(
                            medicalRecordId, questionId)
                    : answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(medicalRecordId);
        } else {
            Long currentUserId = SecurityUtils.getCurrentUserId();
            links = questionId != null
                    ? answerImageRepository.findByAccountIdAndMedicalRecordIdIsNullAndQuestionIdOrderByAnswerImageIdAsc(
                            currentUserId, questionId)
                    : answerImageRepository.findByAccountIdAndMedicalRecordIdIsNullOrderByAnswerImageIdAsc(
                            currentUserId);
        }

        if (links.isEmpty()) {
            return List.of();
        }

        Set<Long> attachmentIds = links.stream()
                .map(AnswerImage::getAttachmentId)
                .collect(Collectors.toSet());
        Map<Long, Attachment> attachmentMap = attachmentRepository.findAllById(attachmentIds)
                .stream()
                .collect(Collectors.toMap(Attachment::getAttachmentId, Function.identity()));

        return links.stream()
                .map(link -> toResponse(link, attachmentMap.get(link.getAttachmentId())))
                .toList();
    }

    @Override
    @Transactional
    public void unlinkAnswerImage(String answerImageIdStr) {
        Long answerImageId = parsePositiveId(requireNonBlank(answerImageIdStr, "id"), "id");
        AnswerImage link = answerImageRepository.findById(answerImageId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy liên kết ảnh câu trả lời: " + answerImageId));

        boolean isPrivileged = isPrivilegedCaller();
        if (link.getMedicalRecordId() != null) {
            MedicalRecord record = medicalRecordRepository.findById(link.getMedicalRecordId())
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án: " + link.getMedicalRecordId()));
            if (!isPrivileged && !record.getPatientId().equals(SecurityUtils.getCurrentPersonId())) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền gỡ liên kết ảnh của hồ sơ khác");
            }
            if (isClosedRecord(record)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT,
                        "Hồ sơ bệnh án đã đóng, không thể gỡ liên kết ảnh");
            }
        } else if (!isPrivileged && !link.getAccountId().equals(SecurityUtils.getCurrentUserId())) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền gỡ liên kết ảnh nháp của tài khoản khác");
        }

        // Unlink only removes answer_images row; underlying tepdinhkem and physical file stay intact.
        answerImageRepository.delete(link);
    }

    private boolean isImageUploadAllowed(FormQuestion question) {
        if (Boolean.TRUE.equals(question.getAllowImage()) || "image_upload".equals(question.getQuestionType())) {
            return true;
        }
        List<FormQuestionOption> options = formQuestionOptionRepository
                .findByQuestionIdOrderByDisplayOrderAsc(question.getQuestionId());
        return options.stream().anyMatch(opt -> Boolean.TRUE.equals(opt.getTriggerImageUpload()));
    }

    private boolean canCallerUseAttachmentForRecord(Attachment attachment, Long medicalRecordId, Long currentUserId) {
        if (attachment.getMedicalRecordId() == null || !attachment.getMedicalRecordId().equals(medicalRecordId)) {
            return attachment.getAccountId() != null && attachment.getAccountId().equals(currentUserId);
        }
        return true;
    }

    private boolean isClosedRecord(MedicalRecord record) {
        return "completed".equalsIgnoreCase(record.getStatus())
                || "cancelled".equalsIgnoreCase(record.getStatus());
    }

    private boolean isPrivilegedCaller() {
        return SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("ADMIN") || SecurityUtils.hasRole("QUAN_TRI");
    }

    private AnswerImageLinkResponse toResponse(AnswerImage entity, Attachment attachment) {
        if (attachment == null) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy tệp đính kèm: " + entity.getAttachmentId());
        }
        return AnswerImageLinkResponse.builder()
                .id(String.valueOf(entity.getAnswerImageId()))
                .medicalRecordId(entity.getMedicalRecordId() != null
                        ? String.valueOf(entity.getMedicalRecordId())
                        : null)
                .questionId(entity.getQuestionId())
                .optionValue(entity.getOptionValue())
                .attachmentId(String.valueOf(entity.getAttachmentId()))
                .attachment(toImageAttachmentResponse(attachment))
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ImageAttachmentResponse toImageAttachmentResponse(Attachment attachment) {
        String idStr = String.valueOf(attachment.getAttachmentId());
        String resolvedUrl = storageService.resolvePublicUrl(
                attachment.getAttachmentId(), attachment.getUrl(), attachment.getStoragePath());
        String fileUrl = (resolvedUrl != null && !resolvedUrl.isBlank()) ? resolvedUrl : attachment.getUrl();

        return ImageAttachmentResponse.builder()
                .id(idStr)
                .attachmentId(idStr)
                .fileUrl(fileUrl)
                .mediaType(attachment.getMediaType())
                .category(attachment.getPurposeCategory())
                .description(attachment.getFileDescription())
                .sizeBytes(attachment.getSizeBytes())
                .mimeType(resolveMimeType(attachment))
                .createdAt(attachment.getCreatedAt())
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

    private String requireNonBlank(String value, String paramName) {
        if (value == null || value.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu tham số bắt buộc: " + paramName);
        }
        return value.trim();
    }

    private Long parseOptionalPositiveId(String rawId, String paramName) {
        if (rawId == null || rawId.isBlank()) {
            return null;
        }
        return parsePositiveId(rawId, paramName);
    }

    private Long parsePositiveId(String rawId, String paramName) {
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
}
