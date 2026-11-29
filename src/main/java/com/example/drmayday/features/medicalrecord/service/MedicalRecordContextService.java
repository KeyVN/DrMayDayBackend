package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.AllergyContextResponse;
import com.example.drmayday.features.medicalrecord.dto.InfectionStatusResponse;
import com.example.drmayday.features.medicalrecord.dto.PreviousEpisodesResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertAllergyContextRequest;
import com.example.drmayday.features.medicalrecord.dto.UpsertInfectionStatusRequest;
import com.example.drmayday.features.medicalrecord.dto.UpsertPreviousEpisodesRequest;

public interface MedicalRecordContextService {
    /** MEDICAL_RECORDS_UPSERT_ALLERGY_CONTEXT - Creates or updates suspected allergy triggers, exposure-to-onset interval, and prior reaction history for a medical record. */
    AllergyContextResponse upsertAllergyContext(UpsertAllergyContextRequest request);
    /** MEDICAL_RECORDS_UPSERT_PREVIOUS_EPISODES - Creates or updates prior chronic-urticaria episode history, including onset age, episode count, course, manifestations, and emergency or inpatient care. */
    PreviousEpisodesResponse upsertPreviousEpisodes(UpsertPreviousEpisodesRequest request);
    /** MEDICAL_RECORDS_UPSERT_INFECTION_STATUS - Creates or updates related infection symptoms, affected systems, and timing for an acute-urticaria medical record. */
    InfectionStatusResponse upsertInfectionStatus(UpsertInfectionStatusRequest request);
}
