package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.AddVitalSignsRequest;
import com.example.drmayday.features.medicalrecord.dto.VitalSignsResponse;

import java.util.List;

public interface VitalSignsService {
    /** MEDICAL_RECORDS_ADD_VITAL_SIGNS - Adds an exam-linked measurement of vital signs and physical-organ findings for CAP monitoring or MAN examination. */
    VitalSignsResponse addVitalSigns(AddVitalSignsRequest req);
    /** MEDICAL_RECORDS_GET_LIST_VITAL_SIGNS - Returns vital-signs and physical-examination entries for an exam, ordered by measurement time. */
    List<VitalSignsResponse> getListVitalSigns(String examId);
}
