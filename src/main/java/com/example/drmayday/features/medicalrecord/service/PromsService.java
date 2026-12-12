package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.PromsResultResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertPromsRequest;

public interface PromsService {

    PromsResultResponse getExamProms(Long examId);

    PromsResultResponse upsertExamProms(Long examId, UpsertPromsRequest request);
}
