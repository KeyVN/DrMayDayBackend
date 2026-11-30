package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.features.medicalrecord.dto.CreateExamRequest;
import com.example.drmayday.features.medicalrecord.dto.ExamDetailResponse;
import com.example.drmayday.features.medicalrecord.dto.ExamResponse;
import com.example.drmayday.features.medicalrecord.dto.ExamSummaryResponse;
import com.example.drmayday.features.medicalrecord.dto.UpdateExamRequest;

import java.util.List;
import org.springframework.data.domain.Page;

public interface ExamService {
    /** MEDICAL_RECORDS_CREATE_EXAM - Creates an exam under a medical record and initializes the matching empty CAP or MAN exam subtype. */
    ExamResponse createExam(CreateExamRequest request);
    /** MEDICAL_RECORDS_GET_LIST_EXAMS - Returns all exam summaries for a medical record, ordered by visit number or exam date. */
    List<ExamSummaryResponse> getListExams(Long recordId);
    /** MEDICAL_RECORDS_GET_LIST_EXAMS - Returns a page of exam summaries for a medical record, ordered by visit number or exam date. */
    Page<ExamSummaryResponse> getListExams(Long recordId, int page, int pageSize);
    /** MEDICAL_RECORDS_GET_EXAM_DETAILS - Returns general exam information together with the CAP or MAN subtype data for the requested exam. */
    ExamDetailResponse getExamDetails(Long examId);
    /** MEDICAL_RECORDS_UPDATE_EXAM - Updates general exam fields such as fever, temperature, serum collection, follow-up date, visit summary, next-visit plan, and instructions. */
    ExamResponse updateExam(Long examId, UpdateExamRequest request);

    /** Ensures an initial MedicalVisit and CAP/MAN subtype row exist for the medical record bridge. */
    MedicalVisit ensurePrimaryVisitBridge(Long recordId, Long doctorPersonId);
}
