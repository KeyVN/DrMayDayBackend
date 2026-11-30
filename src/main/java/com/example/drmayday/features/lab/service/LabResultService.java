package com.example.drmayday.features.lab.service;

import com.example.drmayday.features.lab.dto.LabResultResponse;
import com.example.drmayday.features.lab.dto.UpsertLabResultsRequest;

public interface LabResultService {

    /** LAB_UPSERT_LAB_RESULTS - Creates or replaces a CAP/MAN clinical laboratory result. */
    LabResultResponse upsertLabResults(UpsertLabResultsRequest req);

    /** LAB_GET_LAB_RESULTS - Returns the clinical laboratory result for an exam session. */
    LabResultResponse getLabResults(Long examId);
}
