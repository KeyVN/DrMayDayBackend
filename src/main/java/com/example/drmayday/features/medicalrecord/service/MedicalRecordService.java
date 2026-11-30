package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.features.medicalrecord.dto.*;
import org.springframework.data.domain.Page;

import java.util.List;

public interface MedicalRecordService {

    /** MEDICAL_RECORDS_CREATE_MEDICAL_RECORD - Creates a patient medical record, derives its CAP or MAN type using the six-week classification threshold, and initializes the matching empty subtype. */
    MedicalRecordResponse createMedicalRecord(CreateMedicalRecordRequest req);

    /** MEDICAL_RECORDS_LIST_MEDICAL_RECORDS - Returns a paginated medical-record list with optional patient, record-type, and status filters. */
    Page<MedicalRecordResponse> listMedicalRecords(String patientId, String loaiBenhAn, String trangThai, int page, int size);

    /** MEDICAL_RECORDS_GET_MEDICAL_RECORD - Returns the medical-record fields, CAP or MAN subtype, diagnosis, personal history, allergy context, and the applicable previous-episodes or infection-status context. */
    MedicalRecordDetailResponse getMedicalRecord(String id);

    /** MEDICAL_RECORDS_UPDATE_MEDICAL_RECORD - Updates administrative and care-direction fields on the medical-record record without changing its clinical subtype data. */
    MedicalRecordResponse updateMedicalRecord(String id, UpdateMedicalRecordRequest req);

    /** MEDICAL_RECORDS_DELETE_MEDICAL_RECORD - Deletes a medical record only when it has no dependent data such as exams, prescriptions, or files restricted by foreign keys. */
    void deleteMedicalRecord(String id);

    /** MEDICAL_RECORDS_GET_PATIENT_RECORD_HISTORY - Returns the exam history associated with the specified patient. */
    List<ExamHistoryResponse> getPatientRecordHistory(String patientId);

    /** MEDICAL_RECORDS_UPSERT_SELF_HISTORY - Creates or updates a patient's record-level history, including atopic, thyroid, autoimmune, allergy, anaphylaxis, chronic infection, and other disease history. */
    SelfHistoryResponse upsertSelfHistory(UpsertSelfHistoryRequest req);

    List<ClassifyQuestionResponse> getClassifyQuestions();

    ClassifyTemplateResponse classifyTemplate(ClassifyTemplateRequest req);

    SlideMedicalRecordDetailResponse createSlideMedicalRecord(SlideCreateMedicalRecordRequest req);

    SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> getMySlideMedicalRecords(String status, int page, int limit);

    SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> listSlideMedicalRecords(
            String status, String patientId, String assignedDoctorId, int page, int limit);

    SlideMedicalRecordSummaryResponse getSlideMedicalRecordSummary(String id);

    SlideMedicalRecordDetailResponse getSlideMedicalRecordDetail(String id);

    SlideMedicalRecordDetailResponse upsertSlideAnswers(String id, SlideUpsertAnswersRequest req);

    SlideMedicalRecordSummaryResponse claimSlideMedicalRecord(String id);

    SlideMedicalRecordDetailResponse closeSlideMedicalRecord(String id, SlideCloseMedicalRecordRequest req);
}
