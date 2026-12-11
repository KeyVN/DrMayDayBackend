package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.LesionLocation;
import com.example.drmayday.entity.LesionPhoto;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPageResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoResponse;
import com.example.drmayday.features.lesion.service.SlideLesionTrackingService;
import com.example.drmayday.features.media.service.StorageService;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.LesionLocationRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.SkinLesionEpisodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementation of Slide 9 three-tier lesion tracking service (Episode -> Location -> Photo).
 */
@Service
@RequiredArgsConstructor
public class SlideLesionTrackingServiceImpl implements SlideLesionTrackingService {

    private static final String MR_ACTIVE_ALIAS = "mr-active-001";
    private static final String RECORD_TYPE_CHRONIC = "MAN";
    private static final Set<String> TERMINAL_RECORD_STATUSES = Set.of("completed", "cancelled");
    private static final Set<String> VALID_DURATION_UNITS = Set.of("hour", "day");
    private static final Set<String> VALID_MILESTONES = Set.of("start", "peak", "normal");
    private static final int MAX_PAGE_LIMIT = 100;
    private static final int MAX_VARCHAR_255 = 255;
    private static final int MAX_VARCHAR_100 = 100;
    private static final int MAX_URL_LENGTH = 500;
    private static final BigDecimal MAX_LOCAL_AUAS = new BigDecimal("999.99");
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final SkinLesionEpisodeRepository skinLesionEpisodeRepository;
    private final LesionLocationRepository lesionLocationRepository;
    private final LesionPhotoRepository lesionPhotoRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final AttachmentRepository attachmentRepository;
    private final StorageService storageService;

    @Override
    @Transactional(readOnly = true)
    public SlideLesionPageResponse listEpisodes(String medicalRecordIdParam, int page, int limit) {
        validatePagination(page, limit);
        Pageable pageable = PageRequest.of(page - 1, limit);

        MedicalRecord resolvedRecord = resolveRecordForList(medicalRecordIdParam);
        Page<SkinLesionEpisode> episodePage = resolvedRecord != null
                ? skinLesionEpisodeRepository.findByRecordIdForSlide(resolvedRecord.getMedicalRecordId(), pageable)
                : skinLesionEpisodeRepository.findAllForSlide(pageable);

        List<SlideLesionEpisodeResponse> items = episodePage.getContent().stream()
                .map(this::toEpisodeResponse)
                .toList();

        return SlideLesionPageResponse.builder()
                .items(items)
                .page(page)
                .limit(limit)
                .totalRecords(episodePage.getTotalElements())
                .totalPages(episodePage.getTotalPages())
                .build();
    }

    @Override
    @Transactional
    public SlideLesionEpisodeResponse createEpisode(SlideLesionEpisodeRequest request) {
        if (request == null || isBlank(request.getName()) || request.getOccurredAt() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu thông tin bắt buộc cho đợt tổn thương (name, occurred_at)");
        }

        MedicalRecord record = resolveRecordForPatientCreate(request.getMedicalRecordId());
        String name = normalizeRequiredString(request.getName(), MAX_VARCHAR_255, "name");
        ContextAndMedication normalized = normalizeContextAndMedication(
                request.getContextTags(), request.getContextOther(),
                request.getMedicationName(), request.getMedicationTakenAgo(),
                request.getMedicationUnit(), request.getDescription());

        OffsetDateTime now = OffsetDateTime.now();
        Long recordId = record.getMedicalRecordId();
        Long chronicRecordId = RECORD_TYPE_CHRONIC.equalsIgnoreCase(record.getMedicalRecordType()) ? recordId : null;

        SkinLesionEpisode episode = SkinLesionEpisode.builder()
                .patientId(record.getPatientId())
                .medicalRecordId(recordId)
                .chronicMedicalRecordId(chronicRecordId)
                .episodeName(name)
                .onsetAt(request.getOccurredAt())
                .onsetContext(normalized.serializedTags())
                .otherOnsetContext(normalized.contextOther())
                .medicationUsedNearOnset(normalized.medicationName())
                .medicationUseDurationBeforeOnset(normalized.medicationDuration())
                .durationUnit(normalized.medicationUnit())
                .episodeDetails(normalized.description())
                .createdAt(now)
                .updatedAt(now)
                .build();

        SkinLesionEpisode saved = skinLesionEpisodeRepository.saveAndFlush(episode);
        return toEpisodeResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public SlideLesionEpisodeResponse getEpisode(String episodeIdStr) {
        Long episodeId = parsePositiveId(episodeIdStr, "id");
        SkinLesionEpisode episode = requireReadableEpisode(episodeId);
        return toEpisodeResponse(episode);
    }

    @Override
    @Transactional
    public SlideLesionEpisodeResponse updateEpisode(String episodeIdStr, SlideLesionEpisodeRequest request) {
        Long episodeId = parsePositiveId(episodeIdStr, "id");
        SkinLesionEpisode episode = requireWritableEpisode(episodeId);

        if (request == null) {
            return toEpisodeResponse(episode);
        }

        if (request.getName() != null) {
            episode.setEpisodeName(normalizeRequiredString(request.getName(), MAX_VARCHAR_255, "name"));
        }
        if (request.getOccurredAt() != null) {
            episode.setOnsetAt(request.getOccurredAt());
        }
        if (request.isContextTagsProvided()) {
            episode.setOnsetContext(serializeContextTags(request.getContextTags()));
        }
        if (request.isContextOtherProvided()) {
            episode.setOtherOnsetContext(trimToNull(request.getContextOther()));
        }
        if (request.isMedicationNameProvided()) {
            episode.setMedicationUsedNearOnset(
                    normalizeOptionalString(request.getMedicationName(), MAX_VARCHAR_255, "medication_name"));
        }
        if (request.isMedicationTakenAgoProvided()) {
            episode.setMedicationUseDurationBeforeOnset(formatMedicationTakenAgo(request.getMedicationTakenAgo()));
        }
        if (request.isMedicationUnitProvided()) {
            episode.setDurationUnit(normalizeDurationUnit(request.getMedicationUnit()));
        }
        if (request.isDescriptionProvided()) {
            episode.setEpisodeDetails(trimToNull(request.getDescription()));
        }

        episode.setUpdatedAt(OffsetDateTime.now());
        SkinLesionEpisode saved = skinLesionEpisodeRepository.saveAndFlush(episode);
        return toEpisodeResponse(saved);
    }

    @Override
    @Transactional
    public void deleteEpisode(String episodeIdStr) {
        Long episodeId = parsePositiveId(episodeIdStr, "id");
        SkinLesionEpisode episode = requireWritableEpisode(episodeId);

        // Delete child tiers sequentially due to ON DELETE RESTRICT FKs while keeping tepdinhkem intact.
        lesionPhotoRepository.deleteBySkinLesionEpisodeId(episodeId);
        lesionLocationRepository.deleteBySkinLesionEpisodeId(episodeId);
        skinLesionEpisodeRepository.delete(episode);
        skinLesionEpisodeRepository.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlideLesionLocationResponse> listLocationsByEpisode(String episodeIdStr) {
        Long episodeId = parsePositiveId(episodeIdStr, "episode_id");
        requireReadableEpisode(episodeId);
        return lesionLocationRepository
                .findBySkinLesionEpisodeIdOrderByCreatedAtAscLesionLocationIdAsc(episodeId)
                .stream()
                .map(this::toLocationResponse)
                .toList();
    }

    @Override
    @Transactional
    public SlideLesionLocationResponse createLocation(SlideLesionLocationRequest request) {
        if (request == null || isBlank(request.getEpisodeId()) || isBlank(request.getBodyPart())) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu thông tin bắt buộc cho vị trí tổn thương (episode_id, body_part)");
        }

        Long episodeId = parsePositiveId(request.getEpisodeId(), "episode_id");
        SkinLesionEpisode episode = requireWritableEpisode(episodeId);

        String bodyPart = normalizeRequiredString(request.getBodyPart(), MAX_VARCHAR_255, "body_part");
        ContextAndMedication normalized = normalizeContextAndMedication(
                request.getContextTags(), request.getContextOther(),
                request.getMedicationName(), request.getMedicationTakenAgo(),
                request.getMedicationUnit(), request.getDescription());

        OffsetDateTime now = OffsetDateTime.now();
        LesionLocation location = LesionLocation.builder()
                .skinLesionEpisodeId(episode.getSkinLesionEpisodeId())
                .bodyLocation(bodyPart)
                .onsetContext(normalized.serializedTags())
                .otherOnsetContext(normalized.contextOther())
                .relatedMedicationName(normalized.medicationName())
                .medicationUseDurationBeforeOnset(normalized.medicationDuration())
                .durationUnit(normalized.medicationUnit())
                .description(normalized.description())
                .createdAt(now)
                .updatedAt(now)
                .build();

        LesionLocation saved = lesionLocationRepository.saveAndFlush(location);
        return toLocationResponse(saved);
    }

    @Override
    @Transactional
    public SlideLesionLocationResponse updateLocation(String locationIdStr, SlideLesionLocationRequest request) {
        Long locationId = parsePositiveId(locationIdStr, "id");
        LesionLocation location = requireWritableLocation(locationId);

        if (request == null) {
            return toLocationResponse(location);
        }

        if (request.getBodyPart() != null) {
            location.setBodyLocation(normalizeRequiredString(request.getBodyPart(), MAX_VARCHAR_255, "body_part"));
        }
        if (request.isContextTagsProvided()) {
            location.setOnsetContext(serializeContextTags(request.getContextTags()));
        }
        if (request.isContextOtherProvided()) {
            location.setOtherOnsetContext(trimToNull(request.getContextOther()));
        }
        if (request.isMedicationNameProvided()) {
            location.setRelatedMedicationName(
                    normalizeOptionalString(request.getMedicationName(), MAX_VARCHAR_255, "medication_name"));
        }
        if (request.isMedicationTakenAgoProvided()) {
            location.setMedicationUseDurationBeforeOnset(formatMedicationTakenAgo(request.getMedicationTakenAgo()));
        }
        if (request.isMedicationUnitProvided()) {
            location.setDurationUnit(normalizeDurationUnit(request.getMedicationUnit()));
        }
        if (request.isDescriptionProvided()) {
            location.setDescription(trimToNull(request.getDescription()));
        }

        location.setUpdatedAt(OffsetDateTime.now());
        LesionLocation saved = lesionLocationRepository.saveAndFlush(location);
        return toLocationResponse(saved);
    }

    @Override
    @Transactional
    public void deleteLocation(String locationIdStr) {
        Long locationId = parsePositiveId(locationIdStr, "id");
        LesionLocation location = requireWritableLocation(locationId);

        // Delete child photos first due to fk_anhtonthuong_vitritonthuong ON DELETE RESTRICT; keep tepdinhkem intact.
        lesionPhotoRepository.deleteByLesionLocationId(locationId);
        lesionLocationRepository.delete(location);
        lesionLocationRepository.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlideLesionPhotoResponse> listPhotosByLocation(String locationIdStr) {
        Long locationId = parsePositiveId(locationIdStr, "location_id");
        LesionLocation location = lesionLocationRepository.findById(locationId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy vị trí tổn thương: " + locationId));
        requireReadableEpisode(location.getSkinLesionEpisodeId());

        List<LesionPhoto> photos = lesionPhotoRepository
                .findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc(locationId);
        return mapPhotosWithAttachments(photos);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlideLesionPhotoResponse> listPhotosByEpisode(String episodeIdStr) {
        Long episodeId = parsePositiveId(episodeIdStr, "episode_id");
        requireReadableEpisode(episodeId);

        List<LesionPhoto> photos = lesionPhotoRepository
                .findBySkinLesionEpisodeIdOrderByPhotographedAtAscPhotoIdAsc(episodeId);
        return mapPhotosWithAttachments(photos);
    }

    private List<SlideLesionPhotoResponse> mapPhotosWithAttachments(List<LesionPhoto> photos) {
        if (photos.isEmpty()) {
            return List.of();
        }

        Set<Long> attachmentIds = photos.stream()
                .map(LesionPhoto::getAttachmentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Attachment> attachmentMap = attachmentIds.isEmpty()
                ? Map.of()
                : attachmentRepository.findAllById(attachmentIds).stream()
                        .collect(Collectors.toMap(Attachment::getAttachmentId, Function.identity()));

        return photos.stream()
                .map(photo -> toPhotoResponse(photo, attachmentMap.get(photo.getAttachmentId())))
                .toList();
    }

    @Override
    @Transactional
    public SlideLesionPhotoResponse createPhoto(SlideLesionPhotoRequest request) {
        if (request == null
                || isBlank(request.getLocationId())
                || isBlank(request.getAttachmentId())
                || isBlank(request.getMilestone())
                || request.getTakenAt() == null
                || request.getItchScore() == null
                || request.getPainScore() == null
                || request.getBurnScore() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu thông tin bắt buộc cho ảnh tổn thương");
        }

        Long locationId = parsePositiveId(request.getLocationId(), "location_id");
        Long attachmentId = parsePositiveId(request.getAttachmentId(), "attachment_id");

        LesionLocation location = lesionLocationRepository.findById(locationId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy vị trí tổn thương: " + locationId));
        SkinLesionEpisode episode = requireWritableEpisode(location.getSkinLesionEpisodeId());

        String milestone = normalizeAndValidateMilestone(request.getMilestone());
        short itchScore = validateNrsScore(request.getItchScore(), "itch_score");
        short painScore = validateNrsScore(request.getPainScore(), "pain_score");
        short burnScore = validateNrsScore(request.getBurnScore(), "burn_score");
        Integer hivesCount = validateHivesCount(request.getHivesCount());
        BigDecimal localAuas = validateAndNormalizeLocalAuas(request.getLocalAuas());
        String annotatedUrl = normalizeOptionalHttpUrl(request.getAnnotatedUrl(), MAX_URL_LENGTH, "annotated_url");

        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy tệp đính kèm: " + attachmentId));
        Long episodeRecordId = resolveEffectiveRecordId(episode);
        validateAndBindAttachment(attachment, episodeRecordId);

        String resolvedFileUrl = resolveAttachmentPublicUrl(attachment);
        OffsetDateTime now = OffsetDateTime.now();

        LesionPhoto photo = LesionPhoto.builder()
                .attachmentId(attachment.getAttachmentId())
                .skinLesionEpisodeId(location.getSkinLesionEpisodeId())
                .lesionLocationId(location.getLesionLocationId())
                .photographedAt(request.getTakenAt())
                .progressionMilestone(milestone)
                .itchNrsScore(itchScore)
                .painNrsScore(painScore)
                .burningNrsScore(burnScore)
                .whealCount(hivesCount)
                .localAuasIndex(localAuas)
                .imageUrl(truncateIfNeeded(resolvedFileUrl, MAX_URL_LENGTH))
                .annotatedUrl(annotatedUrl)
                .createdAt(now)
                .updatedAt(now)
                .build();

        LesionPhoto saved = lesionPhotoRepository.saveAndFlush(photo);
        return toPhotoResponse(saved, attachment);
    }

    @Override
    @Transactional
    public SlideLesionPhotoResponse updatePhoto(String photoIdStr, SlideLesionPhotoRequest request) {
        Long photoId = parsePositiveId(photoIdStr, "id");
        LesionPhoto photo = lesionPhotoRepository.findById(photoId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy ảnh tổn thương: " + photoId));

        Long episodeId = resolvePhotoEpisodeId(photo);
        SkinLesionEpisode episode = requireWritableEpisode(episodeId);

        Attachment currentAttachment = null;
        if (request != null) {
            if (request.getAttachmentId() != null) {
                Long newAttachmentId = parsePositiveId(request.getAttachmentId(), "attachment_id");
                if (!newAttachmentId.equals(photo.getAttachmentId())) {
                    Attachment newAttachment = attachmentRepository.findById(newAttachmentId)
                            .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                                    "Không tìm thấy tệp đính kèm: " + newAttachmentId));
                    validateAndBindAttachment(newAttachment, resolveEffectiveRecordId(episode));
                    photo.setAttachmentId(newAttachmentId);
                    photo.setImageUrl(truncateIfNeeded(resolveAttachmentPublicUrl(newAttachment), MAX_URL_LENGTH));
                    currentAttachment = newAttachment;
                }
            }
            if (request.getMilestone() != null) {
                photo.setProgressionMilestone(normalizeAndValidateMilestone(request.getMilestone()));
            }
            if (request.getTakenAt() != null) {
                photo.setPhotographedAt(request.getTakenAt());
            }
            if (request.getItchScore() != null) {
                photo.setItchNrsScore(validateNrsScore(request.getItchScore(), "itch_score"));
            }
            if (request.getPainScore() != null) {
                photo.setPainNrsScore(validateNrsScore(request.getPainScore(), "pain_score"));
            }
            if (request.getBurnScore() != null) {
                photo.setBurningNrsScore(validateNrsScore(request.getBurnScore(), "burn_score"));
            }
            if (request.isHivesCountProvided()) {
                photo.setWhealCount(validateHivesCount(request.getHivesCount()));
            }
            if (request.isLocalAuasProvided()) {
                photo.setLocalAuasIndex(validateAndNormalizeLocalAuas(request.getLocalAuas()));
            }
            if (request.isAnnotatedUrlProvided()) {
                photo.setAnnotatedUrl(normalizeOptionalHttpUrl(request.getAnnotatedUrl(), MAX_URL_LENGTH, "annotated_url"));
            }
            photo.setUpdatedAt(OffsetDateTime.now());
            photo = lesionPhotoRepository.saveAndFlush(photo);
        }

        if (currentAttachment == null && photo.getAttachmentId() != null) {
            currentAttachment = attachmentRepository.findById(photo.getAttachmentId()).orElse(null);
        }
        return toPhotoResponse(photo, currentAttachment);
    }

    @Override
    @Transactional
    public void deletePhoto(String photoIdStr) {
        Long photoId = parsePositiveId(photoIdStr, "id");
        LesionPhoto photo = lesionPhotoRepository.findById(photoId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy ảnh tổn thương: " + photoId));
        requireWritableEpisode(resolvePhotoEpisodeId(photo));

        // Keep underlying tepdinhkem record intact when deleting only the lesion photo record.
        lesionPhotoRepository.delete(photo);
        lesionPhotoRepository.flush();
    }

    private MedicalRecord resolveRecordForList(String rawRecordId) {
        String trimmed = trimToNull(rawRecordId);
        if (isPatientCaller()) {
            Long currentPersonId = SecurityUtils.getCurrentPersonId();
            if (trimmed == null || MR_ACTIVE_ALIAS.equalsIgnoreCase(trimmed)) {
                return findActiveRecordOrThrow(currentPersonId);
            }
            Long recordId = parsePositiveId(trimmed, "medical_record_id");
            MedicalRecord record = medicalRecordRepository.findById(recordId)
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án: " + recordId));
            if (!record.getPatientId().equals(currentPersonId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền truy cập hồ sơ bệnh án của người khác");
            }
            return record;
        }

        if (!isPrivilegedCaller()) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền truy cập dữ liệu tổn thương da");
        }

        if (trimmed == null) {
            return null;
        }
        if (MR_ACTIVE_ALIAS.equalsIgnoreCase(trimmed)) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy hồ sơ bệnh án đang hoạt động");
        }
        Long recordId = parsePositiveId(trimmed, "medical_record_id");
        return medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + recordId));
    }

    private MedicalRecord resolveRecordForPatientCreate(String rawRecordId) {
        Long currentPersonId = SecurityUtils.getCurrentPersonId();
        String trimmed = trimToNull(rawRecordId);
        if (trimmed == null || MR_ACTIVE_ALIAS.equalsIgnoreCase(trimmed)) {
            return findActiveRecordOrThrow(currentPersonId);
        }

        Long recordId = parsePositiveId(trimmed, "medical_record_id");
        MedicalRecord record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + recordId));
        if (!record.getPatientId().equals(currentPersonId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền ghi nhận tổn thương cho hồ sơ của người khác");
        }
        if (isTerminalRecordStatus(record.getStatus())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã kết thúc, không thể tạo đợt tổn thương mới");
        }
        return record;
    }

    private MedicalRecord findActiveRecordOrThrow(Long patientPersonId) {
        return medicalRecordRepository
                .findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc(
                        patientPersonId, TERMINAL_RECORD_STATUSES)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Bạn chưa có hồ sơ bệnh án đang hoạt động"));
    }

    private SkinLesionEpisode requireReadableEpisode(Long episodeId) {
        SkinLesionEpisode episode = skinLesionEpisodeRepository.findById(episodeId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy đợt tổn thương da: " + episodeId));
        if (!isPrivilegedCaller()) {
            Long currentPersonId = SecurityUtils.getCurrentPersonId();
            if (!episode.getPatientId().equals(currentPersonId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền truy cập đợt tổn thương của người khác");
            }
        }
        return episode;
    }

    private SkinLesionEpisode requireWritableEpisode(Long episodeId) {
        SkinLesionEpisode episode = skinLesionEpisodeRepository.findById(episodeId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy đợt tổn thương da: " + episodeId));
        Long currentPersonId = SecurityUtils.getCurrentPersonId();
        if (!episode.getPatientId().equals(currentPersonId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền chỉnh sửa đợt tổn thương của người khác");
        }

        Long effectiveRecordId = resolveEffectiveRecordId(episode);
        if (effectiveRecordId != null) {
            MedicalRecord record = medicalRecordRepository.findById(effectiveRecordId)
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án: " + effectiveRecordId));
            if (!record.getPatientId().equals(currentPersonId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền chỉnh sửa tổn thương trên hồ sơ của người khác");
            }
            if (isTerminalRecordStatus(record.getStatus())) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT,
                        "Hồ sơ bệnh án đã kết thúc, không thể thay đổi dữ liệu tổn thương");
            }
        }
        return episode;
    }

    private LesionLocation requireWritableLocation(Long locationId) {
        LesionLocation location = lesionLocationRepository.findById(locationId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy vị trí tổn thương: " + locationId));
        requireWritableEpisode(location.getSkinLesionEpisodeId());
        return location;
    }

    private SlideLesionEpisodeResponse toEpisodeResponse(SkinLesionEpisode entity) {
        Long effectiveRecordId = resolveEffectiveRecordId(entity);
        OffsetDateTime effectiveCreatedAt = entity.getCreatedAt() != null
                ? entity.getCreatedAt()
                : entity.getUpdatedAt();
        OffsetDateTime effectiveUpdatedAt = entity.getUpdatedAt() != null
                ? entity.getUpdatedAt()
                : effectiveCreatedAt;
        OffsetDateTime effectiveOccurredAt = entity.getOnsetAt() != null
                ? entity.getOnsetAt()
                : (effectiveCreatedAt != null ? effectiveCreatedAt : OffsetDateTime.now());

        return SlideLesionEpisodeResponse.builder()
                .id(String.valueOf(entity.getSkinLesionEpisodeId()))
                .medicalRecordId(effectiveRecordId != null ? String.valueOf(effectiveRecordId) : "")
                .name(entity.getEpisodeName() != null ? entity.getEpisodeName() : "")
                .occurredAt(effectiveOccurredAt)
                .contextTags(parseContextTags(entity.getOnsetContext()))
                .contextOther(entity.getOtherOnsetContext())
                .medicationName(entity.getMedicationUsedNearOnset())
                .medicationTakenAgo(parseMedicationTakenAgo(entity.getMedicationUseDurationBeforeOnset()))
                .medicationUnit(normalizeLegacyDurationUnit(entity.getDurationUnit()))
                .description(entity.getEpisodeDetails())
                .createdAt(effectiveCreatedAt)
                .updatedAt(effectiveUpdatedAt)
                .build();
    }

    private SlideLesionLocationResponse toLocationResponse(LesionLocation entity) {
        OffsetDateTime effectiveCreatedAt = entity.getCreatedAt() != null
                ? entity.getCreatedAt()
                : entity.getUpdatedAt();

        return SlideLesionLocationResponse.builder()
                .id(String.valueOf(entity.getLesionLocationId()))
                .episodeId(String.valueOf(entity.getSkinLesionEpisodeId()))
                .bodyPart(entity.getBodyLocation() != null ? entity.getBodyLocation() : "")
                .contextTags(parseContextTags(entity.getOnsetContext()))
                .contextOther(entity.getOtherOnsetContext())
                .medicationName(entity.getRelatedMedicationName())
                .medicationTakenAgo(parseMedicationTakenAgo(entity.getMedicationUseDurationBeforeOnset()))
                .medicationUnit(normalizeLegacyDurationUnit(entity.getDurationUnit()))
                .description(entity.getDescription())
                .createdAt(effectiveCreatedAt)
                .build();
    }

    private SlideLesionPhotoResponse toPhotoResponse(LesionPhoto photo, Attachment attachment) {
        String resolvedFileUrl = attachment != null
                ? resolveAttachmentPublicUrl(attachment)
                : trimToNull(photo.getImageUrl());
        SlideLesionPhotoResponse.AttachmentSummary attachmentSummary = resolvedFileUrl != null
                ? SlideLesionPhotoResponse.AttachmentSummary.builder()
                        .id(String.valueOf(attachment != null ? attachment.getAttachmentId() : photo.getAttachmentId()))
                        .fileUrl(resolvedFileUrl)
                        .build()
                : null;

        OffsetDateTime effectiveCreatedAt = photo.getCreatedAt() != null
                ? photo.getCreatedAt()
                : photo.getUpdatedAt();
        OffsetDateTime effectiveTakenAt = photo.getPhotographedAt() != null
                ? photo.getPhotographedAt()
                : (effectiveCreatedAt != null ? effectiveCreatedAt : OffsetDateTime.now());

        return SlideLesionPhotoResponse.builder()
                .id(String.valueOf(photo.getPhotoId()))
                .locationId(photo.getLesionLocationId() != null ? String.valueOf(photo.getLesionLocationId()) : "")
                .attachmentId(photo.getAttachmentId() != null ? String.valueOf(photo.getAttachmentId()) : "")
                .attachment(attachmentSummary)
                .milestone(normalizeLegacyMilestone(photo.getProgressionMilestone()))
                .takenAt(effectiveTakenAt)
                .itchScore(photo.getItchNrsScore() != null ? photo.getItchNrsScore().intValue() : 0)
                .painScore(photo.getPainNrsScore() != null ? photo.getPainNrsScore().intValue() : 0)
                .burnScore(photo.getBurningNrsScore() != null ? photo.getBurningNrsScore().intValue() : 0)
                .hivesCount(photo.getWhealCount())
                .localAuas(photo.getLocalAuasIndex() != null ? normalizeBigDecimal(photo.getLocalAuasIndex()) : null)
                .annotatedUrl(photo.getAnnotatedUrl())
                .createdAt(effectiveCreatedAt)
                .build();
    }

    private Long resolvePhotoEpisodeId(LesionPhoto photo) {
        if (photo.getSkinLesionEpisodeId() != null) {
            return photo.getSkinLesionEpisodeId();
        }
        if (photo.getLesionLocationId() != null) {
            LesionLocation location = lesionLocationRepository.findById(photo.getLesionLocationId())
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                            "Không tìm thấy vị trí tổn thương: " + photo.getLesionLocationId()));
            return location.getSkinLesionEpisodeId();
        }
        throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                "Không tìm thấy đợt tổn thương cho ảnh: " + photo.getPhotoId());
    }

    private void validateAndBindAttachment(Attachment attachment, Long episodeRecordId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        if (attachment.getMedicalRecordId() != null) {
            if (episodeRecordId == null || !attachment.getMedicalRecordId().equals(episodeRecordId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền sử dụng tệp đính kèm của hồ sơ khác");
            }
            return;
        }
        if (attachment.getAccountId() == null || !attachment.getAccountId().equals(currentUserId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền sử dụng tệp đính kèm của tài khoản khác");
        }
        if (episodeRecordId != null) {
            attachment.setMedicalRecordId(episodeRecordId);
            attachment.setUpdatedAt(OffsetDateTime.now());
            attachmentRepository.saveAndFlush(attachment);
        }
    }

    private String resolveAttachmentPublicUrl(Attachment attachment) {
        String resolvedUrl = storageService.resolvePublicUrl(
                attachment.getAttachmentId(), attachment.getUrl(), attachment.getStoragePath());
        return trimToNull(resolvedUrl) != null ? trimToNull(resolvedUrl) : trimToNull(attachment.getUrl());
    }

    private String normalizeAndValidateMilestone(String rawMilestone) {
        String trimmed = trimToNull(rawMilestone);
        if (trimmed == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "milestone không được để trống");
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        if (!VALID_MILESTONES.contains(normalized)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "milestone không hợp lệ (chỉ chấp nhận start, peak hoặc normal)");
        }
        return normalized;
    }

    private String normalizeLegacyMilestone(String rawMilestone) {
        String trimmed = trimToNull(rawMilestone);
        if (trimmed == null) {
            return "normal";
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        return VALID_MILESTONES.contains(normalized) ? normalized : "normal";
    }

    private short validateNrsScore(Integer value, String fieldName) {
        if (value == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, fieldName + " không được để trống");
        }
        if (value < 0 || value > 10) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    fieldName + " phải là số nguyên từ 0 đến 10");
        }
        return value.shortValue();
    }

    private Integer validateHivesCount(Integer value) {
        if (value != null && value < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "hives_count phải >= 0");
        }
        return value;
    }

    private BigDecimal validateAndNormalizeLocalAuas(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(MAX_LOCAL_AUAS) > 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "local_auas phải nằm trong khoảng từ 0 đến 999.99");
        }
        return normalizeBigDecimal(value.setScale(2, RoundingMode.HALF_UP));
    }

    private String truncateIfNeeded(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private ContextAndMedication normalizeContextAndMedication(
            List<String> contextTags,
            String contextOther,
            String medicationName,
            BigDecimal medicationTakenAgo,
            String medicationUnit,
            String description) {
        return new ContextAndMedication(
                serializeContextTags(contextTags),
                trimToNull(contextOther),
                normalizeOptionalString(medicationName, MAX_VARCHAR_255, "medication_name"),
                formatMedicationTakenAgo(medicationTakenAgo),
                normalizeDurationUnit(medicationUnit),
                trimToNull(description)
        );
    }

    private record ContextAndMedication(
            String serializedTags,
            String contextOther,
            String medicationName,
            String medicationDuration,
            String medicationUnit,
            String description) {
    }

    private Long resolveEffectiveRecordId(SkinLesionEpisode episode) {
        return episode.getMedicalRecordId() != null
                ? episode.getMedicalRecordId()
                : episode.getChronicMedicalRecordId();
    }

    private String serializeContextTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return "[]";
        }
        Set<String> seen = new LinkedHashSet<>();
        List<String> cleaned = new ArrayList<>();
        for (String tag : rawTags) {
            if (tag == null) {
                continue;
            }
            String trimmed = tag.trim();
            if (!trimmed.isEmpty() && seen.add(trimmed)) {
                cleaned.add(trimmed);
            }
        }
        return JSON_MAPPER.writeValueAsString(cleaned);
    }

    private List<String> parseContextTags(String raw) {
        String trimmed = trimToNull(raw);
        if (trimmed == null) {
            return List.of();
        }
        if (trimmed.startsWith("[")) {
            try {
                JsonNode node = JSON_MAPPER.readTree(trimmed);
                if (node.isArray()) {
                    Set<String> seen = new LinkedHashSet<>();
                    List<String> tags = new ArrayList<>();
                    for (JsonNode elem : node) {
                        if (elem.isString()) {
                            String item = elem.asString().trim();
                            if (!item.isEmpty() && seen.add(item)) {
                                tags.add(item);
                            }
                        }
                    }
                    return List.copyOf(tags);
                }
            } catch (JacksonException ignored) {
                return List.of();
            }
        }
        return List.of(trimmed);
    }

    private String formatMedicationTakenAgo(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medication_taken_ago phải lớn hơn hoặc bằng 0");
        }
        BigDecimal normalized = normalizeBigDecimal(value);
        String formatted = normalized.toPlainString();
        if (formatted.length() > MAX_VARCHAR_100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medication_taken_ago vượt quá độ dài cho phép");
        }
        return formatted;
    }

    private BigDecimal parseMedicationTakenAgo(String raw) {
        String trimmed = trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        try {
            return normalizeBigDecimal(new BigDecimal(trimmed));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private BigDecimal normalizeBigDecimal(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }

    private String normalizeDurationUnit(String rawUnit) {
        String trimmed = trimToNull(rawUnit);
        if (trimmed == null) {
            return null;
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        if (!VALID_DURATION_UNITS.contains(normalized)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medication_unit không hợp lệ (chỉ chấp nhận hour hoặc day)");
        }
        return normalized;
    }

    private String normalizeLegacyDurationUnit(String rawUnit) {
        String trimmed = trimToNull(rawUnit);
        if (trimmed == null) {
            return null;
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        return VALID_DURATION_UNITS.contains(normalized) ? normalized : null;
    }

    private void validatePagination(int page, int limit) {
        if (page < 1 || limit < 1 || limit > MAX_PAGE_LIMIT) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Tham số phân trang page phải >= 1 và limit phải từ 1 đến 100");
        }
    }

    private Long parsePositiveId(String rawId, String paramName) {
        String trimmed = trimToNull(rawId);
        if (trimmed == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu tham số bắt buộc: " + paramName);
        }
        try {
            long parsed = Long.parseLong(trimmed);
            if (parsed <= 0) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        paramName + " phải lớn hơn 0");
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    paramName + " không hợp lệ: " + rawId);
        }
    }

    private String normalizeRequiredString(String value, int maxLength, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    fieldName + " không được để trống");
        }
        if (trimmed.length() > maxLength) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    fieldName + " không được vượt quá " + maxLength + " ký tự");
        }
        return trimmed;
    }

    private String normalizeOptionalHttpUrl(String value, int maxLength, String fieldName) {
        String normalized = normalizeOptionalString(value, maxLength, fieldName);
        if (normalized == null) {
            return null;
        }
        try {
            URI uri = URI.create(normalized);
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        fieldName + " phải là đường dẫn HTTP/HTTPS hợp lệ");
            }
            return normalized;
        } catch (IllegalArgumentException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    fieldName + " phải là đường dẫn HTTP/HTTPS hợp lệ");
        }
    }

    private String normalizeOptionalString(String value, int maxLength, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    fieldName + " không được vượt quá " + maxLength + " ký tự");
        }
        return trimmed;
    }

    private boolean isPrivilegedCaller() {
        return SecurityUtils.hasRole("DOCTOR")
                || SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("ADMIN")
                || SecurityUtils.hasRole("QUAN_TRI");
    }

    private boolean isPatientCaller() {
        return (SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN"))
                && !isPrivilegedCaller();
    }

    private boolean isTerminalRecordStatus(String status) {
        return status != null && TERMINAL_RECORD_STATUSES.contains(status.toLowerCase(Locale.ROOT));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
