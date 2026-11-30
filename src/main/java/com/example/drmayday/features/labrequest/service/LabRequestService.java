package com.example.drmayday.features.labrequest.service;

import com.example.drmayday.features.labrequest.dto.CreateLabRequestPayload;
import com.example.drmayday.features.labrequest.dto.LabRequestItemResultResponse;
import com.example.drmayday.features.labrequest.dto.LabRequestRecordResponse;
import com.example.drmayday.features.labrequest.dto.UpdateLabResultRequest;

import java.util.List;

public interface LabRequestService {

    LabRequestRecordResponse createLabRequest(CreateLabRequestPayload request);

    List<LabRequestRecordResponse> getLabRequestsByMedicalRecord(String medicalRecordId);

    LabRequestItemResultResponse updateLabResult(String labRequestItemId, UpdateLabResultRequest request);
}
