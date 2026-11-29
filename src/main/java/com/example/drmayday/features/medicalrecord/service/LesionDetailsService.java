package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.AddLesionDetailsBulkRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailResponse;
import com.example.drmayday.features.medicalrecord.dto.UpdateLesionDetailRequest;

import java.util.List;

public interface LesionDetailsService {
    /** MEDICAL_RECORDS_ADD_LESION_DETAILS_BULK - Adds one or more lesion-detail entries to an exam and routes each entry to the CAP or MAN storage table based on the exam's record type. */
    List<LesionDetailResponse> addLesionDetailsBulk(AddLesionDetailsBulkRequest req);
    /** MEDICAL_RECORDS_GET_LIST_LESION_DETAILS - Returns lesion details for an exam from the CAP or MAN storage table selected by the exam's record type. */
    List<LesionDetailResponse> getListLesionDetails(String examId);
    /** MEDICAL_RECORDS_UPDATE_LESION_DETAIL - Updates one lesion-detail entry by identifier in the CAP or MAN storage table selected by the supplied record type. */
    LesionDetailResponse updateLesionDetail(String id, String loaiBenhAn, UpdateLesionDetailRequest req);
    /** MEDICAL_RECORDS_DELETE_LESION_DETAIL - Deletes one lesion-detail entry by identifier from the CAP or MAN storage table selected by the supplied record type. */
    void deleteLesionDetail(String id, String loaiBenhAn);
}
