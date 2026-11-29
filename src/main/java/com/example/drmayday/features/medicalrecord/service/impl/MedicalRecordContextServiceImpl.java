package com.example.drmayday.features.medicalrecord.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.*;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordContextService;
import com.example.drmayday.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class MedicalRecordContextServiceImpl implements MedicalRecordContextService {
    private static final Set<String> HISTORY_TYPES = Set.of("Khong", "Phan ve", "Di ung");
    private static final Set<String> HOSPITALIZATION_VALUES = Set.of("Có", "Không", "Không rõ");

    private final MedicalRecordRepository medicalRecordRepository;
    private final AllergyOnsetContextRepository allergyRepository;
    private final PreviousDiseaseEpisodeRepository previousEpisodesRepository;
    private final InfectionStatusRepository infectionRepository;

    public MedicalRecordContextServiceImpl(
            MedicalRecordRepository medicalRecordRepository,
            AllergyOnsetContextRepository allergyRepository,
            PreviousDiseaseEpisodeRepository previousEpisodesRepository,
            InfectionStatusRepository infectionRepository) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.allergyRepository = allergyRepository;
        this.previousEpisodesRepository = previousEpisodesRepository;
        this.infectionRepository = infectionRepository;
    }

    /** MEDICAL_RECORDS_UPSERT_ALLERGY_CONTEXT - Creates or updates suspected allergy triggers, exposure-to-onset interval, and prior reaction history for a medical record. */
    @Override
    @Transactional
    public AllergyContextResponse upsertAllergyContext(UpsertAllergyContextRequest req) {
        MedicalRecord record = requireRecord(req.getRecordId());
        AllergyOnsetContext context = allergyRepository.findByMedicalRecordId(record.getMedicalRecordId())
                .orElseGet(() -> AllergyOnsetContext.builder().medicalRecordId(record.getMedicalRecordId()).build());

        validateAllergyGroup(req.getFoodExposureDuration(), req.getPreviousFoodReaction(),
                req.getFoodHistoryType(), req.getFoodHistoryDetails(), "food");
        validateAllergyGroup(req.getMedicationExposureDuration(), req.getPreviousMedicationReaction(),
                req.getMedicationHistoryType(), req.getMedicationHistoryDetails(), "medication");
        validateAllergyGroup(req.getInsectExposureDuration(), req.getPreviousInsectReaction(),
                req.getInsectHistoryType(), req.getInsectHistoryDetails(), "insect");
        validateAllergyGroup(req.getOtherSymptomDuration(), req.getPreviousOtherTriggerReaction(),
                req.getOtherTriggerHistoryType(), req.getOtherTriggerHistoryDetails(), "other trigger");

        context.setSuspectedFoodTrigger(req.getSuspectedFood());
        context.setFoodTriggerDuration(req.getFoodExposureDuration());
        context.setPreviousFoodReaction(req.getPreviousFoodReaction());
        context.setFoodHistoryType(req.getFoodHistoryType());
        context.setFoodHistoryDescription(req.getFoodHistoryDetails());
        context.setSuspectedMedicationTrigger(req.getSuspectedMedication());
        context.setMedicationTriggerDuration(req.getMedicationExposureDuration());
        context.setPreviousMedicationReaction(req.getPreviousMedicationReaction());
        context.setMedicationHistoryType(req.getMedicationHistoryType());
        context.setMedicationHistoryDescription(req.getMedicationHistoryDetails());
        context.setSuspectedInsectTrigger(req.getSuspectedInsect());
        context.setInsectTriggerDuration(req.getInsectExposureDuration());
        context.setPreviousInsectReaction(req.getPreviousInsectReaction());
        context.setInsectHistoryType(req.getInsectHistoryType());
        context.setInsectHistoryDescription(req.getInsectHistoryDetails());
        context.setSuspectedOtherTrigger(req.getOtherSuspectedTrigger());
        context.setOtherDuration(req.getOtherSymptomDuration());
        context.setPreviousOtherReaction(req.getPreviousOtherTriggerReaction());
        context.setOtherHistoryType(req.getOtherTriggerHistoryType());
        context.setOtherHistoryDescription(req.getOtherTriggerHistoryDetails());
        return AllergyContextResponse.from(allergyRepository.saveAndFlush(context));
    }

    /** MEDICAL_RECORDS_UPSERT_PREVIOUS_EPISODES - Creates or updates prior chronic-urticaria episode history, including onset age, episode count, course, manifestations, and emergency or inpatient care. */
    @Override
    @Transactional
    public PreviousEpisodesResponse upsertPreviousEpisodes(UpsertPreviousEpisodesRequest req) {
        MedicalRecord record = requireRecord(req.getRecordId());
        requireType(record, "MAN");
        validateNonNegative(req.getAgeAtOnset(), "age_at_onset");
        validateNonNegative(req.getPreviousEpisodeCount(), "previous_episode_count");
        validateNonNegative(req.getHospitalizationCount(), "hospitalization_count");
        validateNonNegative(req.getTimeSinceLastEpisode(), "time_since_last_episode");
        if (req.getAgeAtOnset() != null && req.getAgeAtOnset() > Short.MAX_VALUE) {
            invalid("age_at_onset is outside the supported range");
        }
        String hospitalized = req.getPreviousHospitalization();
        if (hospitalized != null && !HOSPITALIZATION_VALUES.contains(hospitalized)) {
            invalid("previous_hospitalization is invalid");
        }
        Integer count = req.getHospitalizationCount();
        if (("Có".equals(hospitalized) && count != null && count == 0)
                || ("Không".equals(hospitalized) && count != null && count != 0)
                || ("Không rõ".equals(hospitalized) && count != null)
                || (hospitalized == null && count != null)) {
            invalid("previous_hospitalization and hospitalization_count are inconsistent");
        }

        PreviousDiseaseEpisode history = previousEpisodesRepository
                .findByMedicalRecordId(record.getMedicalRecordId())
                .orElseGet(() -> PreviousDiseaseEpisode.builder().medicalRecordId(record.getMedicalRecordId()).build());
        history.setPreviousSimilarEpisodes(req.getHadSimilarPreviousEpisodes());
        history.setOnsetAge(req.getAgeAtOnset() != null ? req.getAgeAtOnset().shortValue() : null);
        history.setPreviousEpisodeCount(req.getPreviousEpisodeCount());
        history.setDiseaseCoursePattern(req.getEpisodeCourse());
        history.setWhealManifestation(req.getWhealManifestation());
        history.setAngioedemaManifestation(req.getAngioedemaManifestation());
        history.setOtherManifestationDescription(req.getOtherManifestationDetails());
        history.setPreviouslyHospitalized(hospitalized);
        history.setHospitalizationCount(count);
        history.setTimeSinceLastEpisode(req.getTimeSinceLastEpisode());
        history.setPreviousEpisodeCourse(req.getPreviousEpisodeCourse());
        return PreviousEpisodesResponse.from(previousEpisodesRepository.saveAndFlush(history));
    }

    /** MEDICAL_RECORDS_UPSERT_INFECTION_STATUS - Creates or updates related infection symptoms, affected systems, and timing for an acute-urticaria medical record. */
    @Override
    @Transactional
    public InfectionStatusResponse upsertInfectionStatus(UpsertInfectionStatusRequest req) {
        MedicalRecord record = requireRecord(req.getRecordId());
        requireType(record, "CAP");
        validateNonNegative(req.getRespiratorySymptomDuration(), "respiratory_symptom_duration");
        validateNonNegative(req.getRespiratorySymptomInterval(), "respiratory_symptom_interval");
        validateNonNegative(req.getUrinarySymptomDuration(), "urinary_symptom_duration");
        validateNonNegative(req.getUrinarySymptomInterval(), "urinary_symptom_interval");
        validateNonNegative(req.getSkinSymptomDuration(), "skin_symptom_duration");
        validateNonNegative(req.getSkinSymptomInterval(), "skin_symptom_interval");
        validateNonNegative(req.getOtherSymptomDuration(), "other_symptom_duration");
        validateNonNegative(req.getOtherSymptomInterval(), "other_symptom_interval");
        if (req.getOtherInfectionDetails() != null && req.getOtherInfectionDetails().isBlank()) {
            invalid("other_infection_details must not be blank");
        }

        InfectionStatus status = infectionRepository.findByMedicalRecordId(record.getMedicalRecordId())
                .orElseGet(() -> InfectionStatus.builder().medicalRecordId(record.getMedicalRecordId()).build());
        status.setRespiratoryCough(req.getCough());
        status.setRespiratorySoreThroat(req.getSoreThroat());
        status.setRespiratorySneezing(req.getSneezing());
        status.setRespiratoryRunnyNose(req.getRunnyNose());
        status.setRespiratoryDuration(req.getRespiratorySymptomDuration());
        status.setRespiratoryInterval(req.getRespiratorySymptomInterval());
        status.setUrinaryPainfulUrination(req.getPainfulUrination());
        status.setUrinaryBurningUrination(req.getBurningUrination());
        status.setUrinaryDuration(req.getUrinarySymptomDuration());
        status.setUrinaryInterval(req.getUrinarySymptomInterval());
        status.setSkinAcne(req.getAcne());
        status.setSkinBoils(req.getSkinAbscess());
        status.setSkinDuration(req.getSkinSymptomDuration());
        status.setSkinInterval(req.getSkinSymptomInterval());
        status.setOtherDescription(req.getOtherInfectionDetails());
        status.setOtherDuration(req.getOtherSymptomDuration());
        status.setOtherInterval(req.getOtherSymptomInterval());
        return InfectionStatusResponse.from(infectionRepository.saveAndFlush(status));
    }

    private MedicalRecord requireRecord(Long recordId) {
        if (recordId == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "record_id is required");
        }
        return medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
    }

    private void requireType(MedicalRecord record, String expected) {
        if (!expected.equals(record.getMedicalRecordType())) {
            throw new AppException(ErrorCode.RECORD_TYPE_MISMATCH);
        }
    }

    private void validateAllergyGroup(java.math.BigDecimal duration, Boolean reacted, String historyType,
                                      String details, String field) {
        validateNonNegative(duration, field + "_exposure_duration");
        if (historyType != null && !HISTORY_TYPES.contains(historyType)) {
            invalid(field + "_history_type is invalid");
        }
        if (Boolean.TRUE.equals(reacted) && (details == null || details.isBlank())) {
            invalid(field + "_history_details is required when the previous reaction is true");
        }
        if (!Boolean.TRUE.equals(reacted) && details != null) {
            invalid(field + "_history_details must be omitted unless the previous reaction is true");
        }
    }

    private void validateNonNegative(Integer value, String field) {
        if (value != null && value < 0) invalid(field + " must be non-negative");
    }

    private void validateNonNegative(java.math.BigDecimal value, String field) {
        if (value != null && value.signum() < 0) invalid(field + " must be non-negative");
    }

    private void invalid(String message) {
        throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, message);
    }
}
