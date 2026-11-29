package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.ChronicDiagnosisResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertChronicDiagnosisRequest;

public interface ChronicDiagnosisService {

    /** MEDICAL_RECORDS_UPSERT_CHRONIC_DIAGNOSIS - Creates or updates MAN-level clinical information, including CSU/CIndU diagnosis, subtype, inducible type, and disease course; applies only to MAN records. */
    ChronicDiagnosisResponse upsertChronicDiagnosis(UpsertChronicDiagnosisRequest req);
}
