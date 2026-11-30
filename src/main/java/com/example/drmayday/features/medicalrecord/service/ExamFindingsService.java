package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.AcuteExamFindingsResponse;
import com.example.drmayday.features.medicalrecord.dto.ChronicExamFindingsResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertAcuteExamFindingsRequest;
import com.example.drmayday.features.medicalrecord.dto.UpsertChronicExamFindingsRequest;

public interface ExamFindingsService {
    /** MEDICAL_RECORDS_UPSERT_ACUTE_EXAM_FINDINGS - Creates or updates CAP exam findings covering skin and mucosal, respiratory, circulatory, and digestive symptoms, wheals, and vomiting frequency. */
    AcuteExamFindingsResponse upsertAcuteExamFindings(UpsertAcuteExamFindingsRequest req);
    /** MEDICAL_RECORDS_UPSERT_CHRONIC_EXAM_FINDINGS - Creates or updates MAN exam findings covering wheal characteristics, angioedema sites, the physician-entered AAS7 score, and the follow-up diagnosis. */
    ChronicExamFindingsResponse upsertChronicExamFindings(UpsertChronicExamFindingsRequest req);
    /** MEDICAL_RECORDS_GET_EXAM_DETAILS - Retrieves CAP-specific clinical findings associated with the requested exam. */
    AcuteExamFindingsResponse getAcuteExamFindings(Long examId);
    /** MEDICAL_RECORDS_GET_EXAM_DETAILS - Retrieves MAN-specific clinical findings associated with the requested exam. */
    ChronicExamFindingsResponse getChronicExamFindings(Long examId);
}
