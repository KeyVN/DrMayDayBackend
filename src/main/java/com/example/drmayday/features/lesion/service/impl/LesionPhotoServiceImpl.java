package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.LesionLocation;
import com.example.drmayday.entity.LesionPhoto;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.features.lesion.dto.CreateLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.LesionPhotoResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionPhotoRequest;
import com.example.drmayday.features.lesion.service.LesionPhotoService;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.LesionLocationRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.SkinLesionEpisodeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

@Service
public class LesionPhotoServiceImpl implements LesionPhotoService {

    private static final String IMAGE_MEDIA_TYPE = "IMAGE";
    private static final Set<String> VALID_MILESTONES = Set.of("start", "peak", "normal");
    private static final int MAX_IMAGE_URL = 500;
    private static final int MAX_FUTURE_SKEW_MINUTES = 5;
    private static final BigDecimal MAX_NRS = BigDecimal.TEN;
    private static final BigDecimal MAX_WHEAL_COUNT = BigDecimal.valueOf(Integer.MAX_VALUE);
    private static final BigDecimal MAX_AUAS = new BigDecimal("999.99");
    private static final int AUAS_SCALE = 2;
    private static final String LOCATION_NOT_IN_EPISODE = "location_id does not belong to episode_id";

    private final LesionPhotoRepository lesionPhotoRepository;
    private final AttachmentRepository attachmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final SkinLesionEpisodeRepository skinLesionEpisodeRepository;
    private final LesionLocationRepository lesionLocationRepository;
    private final LesionOwnerCheck lesionOwnerCheck;
    private final Clock clock;

    public LesionPhotoServiceImpl(LesionPhotoRepository lesionPhotoRepository,
                                  AttachmentRepository attachmentRepository,
                                  MedicalRecordRepository medicalRecordRepository,
                                  SkinLesionEpisodeRepository skinLesionEpisodeRepository,
                                  LesionLocationRepository lesionLocationRepository,
                                  LesionOwnerCheck lesionOwnerCheck,
                                  Clock clock) {
        this.lesionPhotoRepository = lesionPhotoRepository;
        this.attachmentRepository = attachmentRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.skinLesionEpisodeRepository = skinLesionEpisodeRepository;
        this.lesionLocationRepository = lesionLocationRepository;
        this.lesionOwnerCheck = lesionOwnerCheck;
        this.clock = clock;
    }

    /** LESION_CREATE_LESION_PHOTO - Links an uploaded image to an accessible episode or location. */
    @Override
    @Transactional
    public LesionPhotoResponse createLesionPhoto(CreateLesionPhotoRequest request) {
        // Both required fields are checked before any id is parsed
        requirePresent(request.getAttachmentId(), "attachment_id");
        if (request.getPhotographedAt() == null) {
            throw missing("captured_at");
        }
        Long attachmentId = parsePositiveId(request.getAttachmentId(), "attachment_id");
        Long episodeId = optionalId(request.getEpisodeId(), "episode_id");
        Long locationId = optionalId(request.getLocationId(), "location_id");
        if (episodeId == null && locationId == null) {
            throw new AppException(ErrorCode.PHOTO_NEEDS_EPISODE_OR_LOCATION);
        }

        Attachment attachment = requireOwnedImage(attachmentId);
        Long photoEpisodeId = resolveOwnedEpisodeId(episodeId, locationId);

        OffsetDateTime now = now();
        FieldValues values = validate(new RawFields(
                request.getPhotographedAt(), request.getProgressionMilestone(), request.getItchNrsScore(),
                request.getPainNrsScore(), request.getBurningNrsScore(), request.getWhealCount(),
                request.getLocalAuasIndex(), request.getImageUrl()), now);
        LesionPhoto photo = LesionPhoto.builder()
                .attachmentId(attachmentId)
                .skinLesionEpisodeId(photoEpisodeId)
                .lesionLocationId(locationId)
                .photographedAt(values.photographedAt())
                .progressionMilestone(values.progressionMilestone())
                .itchNrsScore(values.itchNrsScore())
                .painNrsScore(values.painNrsScore())
                .burningNrsScore(values.burningNrsScore())
                .whealCount(values.whealCount())
                .localAuasIndex(values.localAuasIndex())
                .imageUrl(values.imageUrl())
                .createdAt(now)
                .updatedAt(now)
                .build();

        // The relation is not insertable, so the response takes the attachment loaded above
        return toResponse(save(photo), attachment);
    }

    /** LESION_GET_LESION_PHOTOS - Lists photos filtered by an accessible episode and/or location. */
    @Override
    @Transactional(readOnly = true)
    public List<LesionPhotoResponse> getLesionPhotos(String rawLocationId, String rawEpisodeId) {
        if (isBlank(rawLocationId) && isBlank(rawEpisodeId)) {
            throw missing("location_id or episode_id");
        }
        Long locationId = optionalId(rawLocationId, "location_id");
        Long requestedEpisodeId = optionalId(rawEpisodeId, "episode_id");

        SkinLesionEpisode episode = requestedEpisodeId == null ? null : requireEpisode(requestedEpisodeId);
        LesionLocation location = locationId == null ? null : requireLocation(locationId);
        if (location != null && requestedEpisodeId != null) {
            assertLocationInEpisode(location, requestedEpisodeId);
        }
        if (!lesionOwnerCheck.isDoctorOrAdmin()) {
            if (episode != null) {
                lesionOwnerCheck.assertCurrentPatientOwns(episode);
            } else if (location != null) {
                lesionOwnerCheck.assertCurrentPatientOwns(
                        requireEpisode(location.getSkinLesionEpisodeId()));
            }
        }

        List<LesionPhoto> photos = locationId != null
                ? lesionPhotoRepository.findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc(locationId)
                : lesionPhotoRepository.findBySkinLesionEpisodeIdOrderByPhotographedAtAscPhotoIdAsc(
                        requestedEpisodeId);
        return photos.stream()
                .map(photo -> toResponse(photo, photo.getAttachment()))
                .toList();
    }

    /** LESION_EDIT_LESION_PHOTO - Updates clinical fields without changing the file or parent links. */
    @Override
    @Transactional
    public LesionPhotoResponse editLesionPhoto(String rawId, UpdateLesionPhotoRequest request) {
        LesionPhoto photo = requireOwnedPhoto(rawId);
        if (hasNoField(request)) {
            return toResponse(photo, photo.getAttachment());
        }

        OffsetDateTime now = now();
        // Everything is validated before the managed entity is touched
        FieldValues values = validate(new RawFields(
                request.getPhotographedAt(), request.getProgressionMilestone(), request.getItchNrsScore(),
                request.getPainNrsScore(), request.getBurningNrsScore(), request.getWhealCount(),
                request.getLocalAuasIndex(), request.getImageUrl()), now);
        if (request.getPhotographedAt() != null) {
            photo.setPhotographedAt(values.photographedAt());
        }
        if (request.getProgressionMilestone() != null) {
            photo.setProgressionMilestone(values.progressionMilestone());
        }
        if (request.getItchNrsScore() != null) {
            photo.setItchNrsScore(values.itchNrsScore());
        }
        if (request.getPainNrsScore() != null) {
            photo.setPainNrsScore(values.painNrsScore());
        }
        if (request.getBurningNrsScore() != null) {
            photo.setBurningNrsScore(values.burningNrsScore());
        }
        if (request.getWhealCount() != null) {
            photo.setWhealCount(values.whealCount());
        }
        if (request.getLocalAuasIndex() != null) {
            photo.setLocalAuasIndex(values.localAuasIndex());
        }
        if (request.getImageUrl() != null) {
            photo.setImageUrl(values.imageUrl());
        }
        photo.setUpdatedAt(now);

        LesionPhoto saved = save(photo);
        return toResponse(saved, saved.getAttachment());
    }

    /** LESION_DELETE_LESION_PHOTO - Deletes clinical metadata without deleting the attachment file. */
    @Override
    @Transactional
    public void deleteLesionPhoto(String rawId) {
        LesionPhoto photo = requireOwnedPhoto(rawId);
        try {
            // Only the photo row goes: the attachment and its file stay
            lesionPhotoRepository.delete(photo);
            lesionPhotoRepository.flush();
        } catch (ObjectOptimisticLockingFailureException ex) {
            // A concurrent delete removed the row first
            throw new AppException(ErrorCode.LESION_PHOTO_NOT_FOUND);
        }
    }

    private LesionPhoto save(LesionPhoto photo) {
        try {
            return lesionPhotoRepository.saveAndFlush(photo);
        } catch (ObjectOptimisticLockingFailureException ex) {
            // The row being updated was deleted concurrently
            throw new AppException(ErrorCode.LESION_PHOTO_NOT_FOUND);
        } catch (DataIntegrityViolationException ex) {
            if (LesionSqlErrors.isForeignKeyViolation(ex)) {
                throw missingParent(LesionSqlErrors.constraintName(ex));
            }
            throw invalid("Dữ liệu ảnh tổn thương không hợp lệ");
        }
    }

    // A parent was deleted while the photo was being written; the names come from sql/init.sql
    private static AppException missingParent(String constraint) {
        return switch (constraint == null ? "" : constraint) {
            case "fk_anhtonthuong_tepdinhkem" -> new AppException(ErrorCode.ATTACHMENT_NOT_FOUND);
            case "fk_anhtonthuong_dottonthuongda" -> new AppException(ErrorCode.LESION_EPISODE_NOT_FOUND);
            case "fk_anhtonthuong_vitritonthuong" -> new AppException(ErrorCode.LESION_LOCATION_NOT_FOUND);
            case "fk_anh_vitri_cung_dot" -> invalid(LOCATION_NOT_IN_EPISODE);
            default -> invalid("Tệp, đợt hoặc vị trí tổn thương không còn hợp lệ");
        };
    }

    // The file belongs to the patient of its medical record, not to the account that uploaded it
    private Attachment requireOwnedImage(Long attachmentId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new AppException(ErrorCode.ATTACHMENT_NOT_FOUND));
        Long ownerId = medicalRecordRepository.findById(attachment.getMedicalRecordId())
            .map(record -> record.getPatientId())
                .orElseThrow(() -> new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));
        lesionOwnerCheck.assertCurrentPatientIs(ownerId);
        if (!IMAGE_MEDIA_TYPE.equals(attachment.getMediaType())) {
            throw new AppException(ErrorCode.IMAGE_FILE_REQUIRED, "attachment must be an image");
        }
        return attachment;
    }

    // The episode to store: the one sent, otherwise the location's own episode
    private Long resolveOwnedEpisodeId(Long episodeId, Long locationId) {
        if (episodeId != null) {
            lesionOwnerCheck.assertCurrentPatientOwns(requireEpisode(episodeId));
        }
        if (locationId == null) {
            return episodeId;
        }
        LesionLocation location = requireLocation(locationId);
        if (episodeId != null) {
            assertLocationInEpisode(location, episodeId);
            return episodeId;
        }
        lesionOwnerCheck.assertCurrentPatientOwns(requireEpisode(location.getSkinLesionEpisodeId()));
        return location.getSkinLesionEpisodeId();
    }

    private LesionPhoto requireOwnedPhoto(String rawId) {
        Long id = parsePositiveId(rawId, "id");
        LesionPhoto photo = lesionPhotoRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.LESION_PHOTO_NOT_FOUND));
        // A row written outside this API may have no episode, so nobody can be shown to own it
        if (photo.getSkinLesionEpisodeId() == null) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }
        SkinLesionEpisode episode = skinLesionEpisodeRepository.findById(photo.getSkinLesionEpisodeId())
                .orElseThrow(() -> new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));
        lesionOwnerCheck.assertCurrentPatientOwns(episode);
        return photo;
    }

    private SkinLesionEpisode requireEpisode(Long episodeId) {
        return skinLesionEpisodeRepository.findById(episodeId)
                .orElseThrow(() -> new AppException(ErrorCode.LESION_EPISODE_NOT_FOUND));
    }

    private LesionLocation requireLocation(Long locationId) {
        return lesionLocationRepository.findById(locationId)
                .orElseThrow(() -> new AppException(ErrorCode.LESION_LOCATION_NOT_FOUND));
    }

    private static void assertLocationInEpisode(LesionLocation location, Long episodeId) {
        if (!episodeId.equals(location.getSkinLesionEpisodeId())) {
            throw invalid(LOCATION_NOT_IN_EPISODE);
        }
    }

    private static boolean isBlank(String raw) {
        return raw == null || raw.isBlank();
    }

    private static AppException missing(String field) {
        return new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Missing required parameter: " + field);
    }

    private static AppException invalid(String message) {
        return new AppException(ErrorCode.INVALID_PARAMETER_VALUE, message);
    }

    private static void requirePresent(String raw, String field) {
        if (isBlank(raw)) {
            throw missing(field);
        }
    }

    private static Long parsePositiveId(String raw, String field) {
        requirePresent(raw, field);
        long id;
        try {
            id = Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            throw invalid(field + " must be a positive integer");
        }
        if (id <= 0) {
            throw invalid(field + " must be a positive integer");
        }
        return id;
    }

    private static Long optionalId(String raw, String field) {
        return isBlank(raw) ? null : parsePositiveId(raw, field);
    }

    // Matches what TIMESTAMPTZ stores and reads return (UTC, microseconds)
    private static OffsetDateTime toStored(OffsetDateTime value) {
        return value.withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    private OffsetDateTime now() {
        return toStored(OffsetDateTime.now(clock));
    }

    // Checks only the fields that were sent, in the order the spec fixes
    private static FieldValues validate(RawFields raw, OffsetDateTime now) {
        return new FieldValues(
                photographedAt(raw.photographedAt(), now),
                milestone(raw.progressionMilestone()),
                nrsScore(raw.itchNrsScore(), "diem_ngua_nrs"),
                nrsScore(raw.painNrsScore(), "diem_dau_nrs"),
                nrsScore(raw.burningNrsScore(), "diem_bong_rat_nrs"),
                whealCount(raw.whealCount()),
                localAuasIndex(raw.localAuasIndex()),
                imageUrl(raw.imageUrl()));
    }

    private static OffsetDateTime photographedAt(OffsetDateTime value, OffsetDateTime now) {
        if (value == null) {
            return null;
        }
        if (value.isAfter(now.plusMinutes(MAX_FUTURE_SKEW_MINUTES))) {
            throw invalid("captured_at must not be in the future");
        }
        return toStored(value);
    }

    private static String milestone(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        String value = raw.trim();
        if (!VALID_MILESTONES.contains(value)) {
            throw new AppException(ErrorCode.INVALID_MILESTONE_VALUE);
        }
        return value;
    }

    // The range check goes first: it is cheap and stops huge numbers such as 1e1000000 before any rescaling
    private static Short nrsScore(BigDecimal value, String field) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0 || value.compareTo(MAX_NRS) > 0) {
            throw new AppException(ErrorCode.SYMPTOM_SCORE_OUT_OF_RANGE, field + " must be between 0 and 10");
        }
        if (!isInteger(value)) {
            throw invalid(field + " must be an integer");
        }
        return value.shortValueExact();
    }

    private static Integer whealCount(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            throw new AppException(ErrorCode.SYMPTOM_SCORE_OUT_OF_RANGE, "wheal_count must not be negative");
        }
        if (value.compareTo(MAX_WHEAL_COUNT) > 0) {
            throw invalid("wheal_count must not exceed " + Integer.MAX_VALUE);
        }
        if (!isInteger(value)) {
            throw invalid("wheal_count must be an integer");
        }
        return value.intValueExact();
    }

    private static BigDecimal localAuasIndex(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0 || value.compareTo(MAX_AUAS) > 0) {
            throw invalid("local_auas_index must be between 0 and " + MAX_AUAS);
        }
        if (value.stripTrailingZeros().scale() > AUAS_SCALE) {
            throw invalid("local_auas_index supports at most 2 decimal places");
        }
        return value.setScale(AUAS_SCALE);
    }

    private static boolean isInteger(BigDecimal value) {
        return value.stripTrailingZeros().scale() <= 0;
    }

    private static String imageUrl(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        String value = raw.trim();
        if (value.length() > MAX_IMAGE_URL) {
            throw invalid("photo_url must not exceed " + MAX_IMAGE_URL + " characters");
        }
        if (!isHttpUrl(value)) {
            throw invalid("photo_url must be a full HTTP or HTTPS URL");
        }
        return value;
    }

    // Other schemes such as javascript: must never reach a client that renders the link
    private static boolean isHttpUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && uri.getHost() != null;
        } catch (URISyntaxException ex) {
            return false;
        }
    }

    private static boolean hasNoField(UpdateLesionPhotoRequest request) {
        return request.getPhotographedAt() == null
                && request.getProgressionMilestone() == null
                && request.getItchNrsScore() == null
                && request.getPainNrsScore() == null
                && request.getBurningNrsScore() == null
                && request.getWhealCount() == null
                && request.getLocalAuasIndex() == null
                && request.getImageUrl() == null;
    }

    private static LesionPhotoResponse toResponse(LesionPhoto photo, Attachment attachment) {
        return LesionPhotoResponse.builder()
                .photoId(photo.getPhotoId())
                .attachmentId(photo.getAttachmentId())
                .episodeId(photo.getSkinLesionEpisodeId())
                .locationId(photo.getLesionLocationId())
                .photographedAt(photo.getPhotographedAt())
                .progressionMilestone(photo.getProgressionMilestone())
                .itchNrsScore(photo.getItchNrsScore())
                .painNrsScore(photo.getPainNrsScore())
                .burningNrsScore(photo.getBurningNrsScore())
                .whealCount(photo.getWhealCount())
                .localAuasIndex(photo.getLocalAuasIndex())
                .imageUrl(photo.getImageUrl())
                .createdAt(photo.getCreatedAt())
                .attachment(new LesionPhotoResponse.AttachmentLink(
                        photo.getAttachmentId(), attachment.getUrl()))
                .build();
    }

    private record RawFields(OffsetDateTime photographedAt, String progressionMilestone, BigDecimal itchNrsScore,
                             BigDecimal painNrsScore, BigDecimal burningNrsScore, BigDecimal whealCount,
                             BigDecimal localAuasIndex, String imageUrl) {
    }

    private record FieldValues(OffsetDateTime photographedAt, String progressionMilestone, Short itchNrsScore,
                               Short painNrsScore, Short burningNrsScore, Integer whealCount,
                               BigDecimal localAuasIndex, String imageUrl) {
    }
}
