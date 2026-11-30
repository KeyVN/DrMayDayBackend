package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.AcuteDiagnosisResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertAcuteDiagnosisRequest;

public interface AcuteDiagnosisService {

    /** MEDICAL_RECORDS_UPSERT_ACUTE_DIAGNOSIS - Creates or updates CAP-level clinical information, including diagnosis, suspected factors, and relevant history; applies only to CAP records. */
    AcuteDiagnosisResponse upsertAcuteDiagnosis(UpsertAcuteDiagnosisRequest req);
}
