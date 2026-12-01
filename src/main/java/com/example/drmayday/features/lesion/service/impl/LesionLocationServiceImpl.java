package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.LesionLocation;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.features.lesion.dto.CreateLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.LesionLocationResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionLocationRequest;
import com.example.drmayday.features.lesion.service.LesionLocationService;
import com.example.drmayday.repository.LesionLocationRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.SkinLesionEpisodeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class LesionLocationServiceImpl implements LesionLocationService {

    private static final String CONTEXT_OTHER = "Khac";
    private static final String CONTEXT_OTHER_ACCENTED = "Khác";
    private static final Set<String> VALID_DURATION_UNITS = Set.of("hour", "day");
    private static final int MAX_BODY_LOCATION = 255;
    private static final int MAX_MEDICATION_NAME = 255;
    private static final int MAX_MEDICATION_DURATION = 100;
    private static final int MAX_ONSET_CONTEXT = 255;
    private static final String LOCATION_HAS_PHOTOS = "Vị trí tổn thương vẫn còn ảnh đính kèm";

    private final LesionLocationRepository lesionLocationRepository;
    private final SkinLesionEpisodeRepository skinLesionEpisodeRepository;
    private final LesionPhotoRepository lesionPhotoRepository;
    private final LesionOwnerCheck lesionOwnerCheck;

    public LesionLocationServiceImpl(LesionLocationRepository lesionLocationRepository,
                                     SkinLesionEpisodeRepository skinLesionEpisodeRepository,
                                     LesionPhotoRepository lesionPhotoRepository,
                                     LesionOwnerCheck lesionOwnerCheck) {
        this.lesionLocationRepository = lesionLocationRepository;
        this.skinLesionEpisodeRepository = skinLesionEpisodeRepository;
        this.lesionPhotoRepository = lesionPhotoRepository;
        this.lesionOwnerCheck = lesionOwnerCheck;
    }

    /** LESION_CREATE_LESION_LOCATION - Creates a body location under an episode owned by the patient. */
    @Override
    @Transactional
    public LesionLocationResponse createLesionLocation(CreateLesionLocationRequest request) {
        Long episodeId = parsePositiveId(request.getEpisodeId(), "episode_id");
        SkinLesionEpisode episode = requireEpisode(episodeId);
        lesionOwnerCheck.assertCurrentPatientOwns(episode);

        String bodyLocation = requireBodyLocation(request.getBodyLocation());
        OnsetContext context = resolveOnsetContext(request.getOnsetContext(), request.getOtherOnsetContext());
        OffsetDateTime now = now();
        LesionLocation location = LesionLocation.builder()
                .skinLesionEpisodeId(episodeId)
                .bodyLocation(bodyLocation)
                .onsetAt(request.getOnsetAt())
                .relatedMedicationName(optionalText(request.getRelatedMedicationName(),
                        MAX_MEDICATION_NAME, "related_medicine_name"))
                .medicationUseDurationBeforeOnset(optionalText(request.getMedicationUseDurationBeforeOnset(),
                        MAX_MEDICATION_DURATION, "medication_duration_before_onset"))
                .onsetContext(context.context())
                .otherOnsetContext(context.other())
                .durationUnit(durationUnit(request.getDurationUnit()))
                .createdAt(now)
                .updatedAt(now)
                .build();

        return toResponse(save(location));
    }

    /** LESION_GET_LESION_LOCATIONS - Lists locations under an accessible episode. */
    @Override
    @Transactional(readOnly = true)
    public List<LesionLocationResponse> getLesionLocations(String rawEpisodeId) {
        Long episodeId = parsePositiveId(rawEpisodeId, "episode_id");
        SkinLesionEpisode episode = requireEpisode(episodeId);
        if (!lesionOwnerCheck.isDoctorOrAdmin()) {
            lesionOwnerCheck.assertCurrentPatientOwns(episode);
        }
        return lesionLocationRepository.findByEpisodeOrdered(episodeId).stream()
                .map(this::toResponse)
                .toList();
    }

    /** LESION_EDIT_LESION_LOCATION - Updates supplied fields without changing the parent episode. */
    @Override
    @Transactional
    public LesionLocationResponse editLesionLocation(String rawId, UpdateLesionLocationRequest request) {
        LesionLocation location = requireOwnedLocation(rawId);
        if (hasNoField(request)) {
            return toResponse(location);
        }

        if (request.getBodyLocation() != null) {
            location.setBodyLocation(requireBodyLocation(request.getBodyLocation()));
        }
        if (request.getOnsetAt() != null) {
            location.setOnsetAt(request.getOnsetAt());
        }
        if (request.getRelatedMedicationName() != null) {
            location.setRelatedMedicationName(optionalText(request.getRelatedMedicationName(),
                    MAX_MEDICATION_NAME, "related_medicine_name"));
        }
        if (request.getMedicationUseDurationBeforeOnset() != null) {
            location.setMedicationUseDurationBeforeOnset(optionalText(request.getMedicationUseDurationBeforeOnset(),
                    MAX_MEDICATION_DURATION, "medication_duration_before_onset"));
        }
        if (request.getOnsetContext() != null || request.getOtherOnsetContext() != null) {
            applyOnsetContext(location, request);
        }
        if (request.getDurationUnit() != null) {
            location.setDurationUnit(durationUnit(request.getDurationUnit()));
        }
        location.setUpdatedAt(now());

        return toResponse(save(location));
    }

    /** LESION_DELETE_LESION_LOCATION - Deletes a location only when it has no photos. */
    @Override
    @Transactional
    public void deleteLesionLocation(String rawId) {
        LesionLocation location = requireOwnedLocation(rawId);
        if (lesionPhotoRepository.existsByLesionLocationId(location.getLesionLocationId())) {
            throw new AppException(ErrorCode.EPISODE_HAS_CHILD_DATA, LOCATION_HAS_PHOTOS);
        }
        try {
            lesionLocationRepository.delete(location);
            lesionLocationRepository.flush();
        } catch (ObjectOptimisticLockingFailureException ex) {
            // A concurrent delete removed the row first
            throw new AppException(ErrorCode.LESION_LOCATION_NOT_FOUND);
        } catch (DataIntegrityViolationException ex) {
            // A photo was attached after the check above
            if (LesionSqlErrors.isForeignKeyViolation(ex)) {
                throw new AppException(ErrorCode.EPISODE_HAS_CHILD_DATA, LOCATION_HAS_PHOTOS);
            }
            throw ex;
        }
    }

    private LesionLocation save(LesionLocation location) {
        try {
            return lesionLocationRepository.saveAndFlush(location);
        } catch (ObjectOptimisticLockingFailureException ex) {
            // The row being updated was deleted concurrently
            throw new AppException(ErrorCode.LESION_LOCATION_NOT_FOUND);
        } catch (DataIntegrityViolationException ex) {
            if (LesionSqlErrors.isForeignKeyViolation(ex)) {
                // The episode was deleted while the location was being written
                throw new AppException(ErrorCode.LESION_EPISODE_NOT_FOUND);
            }
            if (LesionSqlErrors.isCheckViolation(ex)) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        "occurrence_context and other_occurrence_context are inconsistent");
            }
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Dữ liệu vị trí tổn thương không hợp lệ");
        }
    }

    // Matches what TIMESTAMPTZ stores and reads return (UTC, microseconds), so the create response
    // echoes the stored value instead of a JVM zone value Postgres would round
    private static OffsetDateTime now() {
        return OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    private SkinLesionEpisode requireEpisode(Long episodeId) {
        return skinLesionEpisodeRepository.findById(episodeId)
                .orElseThrow(() -> new AppException(ErrorCode.LESION_EPISODE_NOT_FOUND));
    }

    private LesionLocation requireOwnedLocation(String rawId) {
        Long id = parsePositiveId(rawId, "id");
        LesionLocation location = lesionLocationRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.LESION_LOCATION_NOT_FOUND));
        lesionOwnerCheck.assertCurrentPatientOwns(requireEpisode(location.getSkinLesionEpisodeId()));
        return location;
    }

    private Long parsePositiveId(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: " + field);
        }
        long id;
        try {
            id = Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, field + " phải là số nguyên dương");
        }
        if (id <= 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, field + " phải là số nguyên dương");
        }
        return id;
    }

    private String requireBodyLocation(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AppException(ErrorCode.BODY_PART_CANNOT_BE_EMPTY);
        }
        return maxLength(raw.trim(), MAX_BODY_LOCATION, "body_location");
    }

    private String optionalText(String raw, int max, String field) {
        String value = trimToNull(raw);
        return value == null ? null : maxLength(value, max, field);
    }

    private static String trimToNull(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim();
    }

    private String maxLength(String value, int max, String field) {
        if (value.length() > max) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    field + " must not exceed " + max + " characters");
        }
        return value;
    }

    private static boolean isOtherContext(String context) {
        if (context == null) {
            return false;
        }
        String value = context.trim();
        return CONTEXT_OTHER.equalsIgnoreCase(value) || CONTEXT_OTHER_ACCENTED.equalsIgnoreCase(value);
    }

    // The pair must satisfy the database check ck_vitritonthuong_hoancanh
    private OnsetContext resolveOnsetContext(String rawContext, String rawOther) {
        String context = optionalText(rawContext, MAX_ONSET_CONTEXT, "occurrence_context");
        String other = trimToNull(rawOther);
        if (isOtherContext(context)) {
            if (other == null) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        "other_occurrence_context is required when occurrence_context is Khac");
            }
            return new OnsetContext(CONTEXT_OTHER, other);
        }
        if (other != null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "other_occurrence_context is only allowed when occurrence_context is Khac");
        }
        return new OnsetContext(context, null);
    }

    // A missing side keeps the stored value; the stored detail survives only while the context stays "Khac"
    private void applyOnsetContext(LesionLocation location, UpdateLesionLocationRequest request) {
        String context = request.getOnsetContext() != null
                ? request.getOnsetContext()
                : location.getOnsetContext();
        String other = request.getOtherOnsetContext() != null
                ? request.getOtherOnsetContext()
                : (isOtherContext(context) ? location.getOtherOnsetContext() : null);
        OnsetContext resolved = resolveOnsetContext(context, other);
        location.setOnsetContext(resolved.context());
        location.setOtherOnsetContext(resolved.other());
    }

    private String durationUnit(String raw) {
        String value = trimToNull(raw);
        if (value == null) {
            return null;
        }
        String unit = value.toLowerCase(Locale.ROOT);
        if (!VALID_DURATION_UNITS.contains(unit)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "time_unit must be hour or day");
        }
        return unit;
    }

    private static boolean hasNoField(UpdateLesionLocationRequest request) {
        return request.getBodyLocation() == null
                && request.getOnsetAt() == null
                && request.getRelatedMedicationName() == null
                && request.getMedicationUseDurationBeforeOnset() == null
                && request.getOnsetContext() == null
                && request.getOtherOnsetContext() == null
                && request.getDurationUnit() == null;
    }

    private LesionLocationResponse toResponse(LesionLocation location) {
        return LesionLocationResponse.builder()
                .locationId(location.getLesionLocationId())
                .episodeId(location.getSkinLesionEpisodeId())
                .bodyLocation(location.getBodyLocation())
                .onsetAt(location.getOnsetAt())
                .relatedMedicationName(location.getRelatedMedicationName())
                .medicationUseDurationBeforeOnset(location.getMedicationUseDurationBeforeOnset())
                .onsetContext(location.getOnsetContext())
                .otherOnsetContext(location.getOtherOnsetContext())
                .durationUnit(location.getDurationUnit())
                .createdAt(location.getCreatedAt())
                .build();
    }

    private record OnsetContext(String context, String other) {
    }
}
