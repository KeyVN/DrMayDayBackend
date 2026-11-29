package com.example.drmayday.features.medicalrecord.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.*;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordService;
import com.example.drmayday.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

@Service
public class MedicalRecordServiceImpl implements MedicalRecordService {

    private static final Logger log = LoggerFactory.getLogger(MedicalRecordServiceImpl.class);
    private static final Set<String> VALID_TYPES = Set.of("CAP", "MAN");
    private static final Set<String> VALID_STATUSES = Set.of("draft", "pending", "in_progress", "completed", "cancelled");
    private static final Set<String> TERMINAL_STATUSES = Set.of("completed", "cancelled");
    private static final Set<String> VALID_FAMILY_HISTORY = Set.of("Co", "Khong", "Khong ro");
    private static final Set<String> VALID_TREATMENT_OUTCOMES = Set.of("Khoi benh", "Do", "Khong do", "Nang hon", "Chet", "Bien chung");
    private static final Set<String> VALID_TRI_STATE = Set.of("CO", "KHONG", "KHONG_RO");
    private final MedicalRecordRepository medicalRecordRepo;
    private final AcuteUrticariaRecordRepository acuteRepo;
    private final ChronicUrticariaRecordRepository chronicRepo;
    private final PersonalMedicalHistoryRepository selfHistoryRepo;
    private final MedicalVisitRepository visitRepo;
    private final PatientRepository patientRepo;
    private final AllergyOnsetContextRepository allergyRepo;
    private final PreviousDiseaseEpisodeRepository previousEpisodesRepo;
    private final InfectionStatusRepository infectionRepo;

    public MedicalRecordServiceImpl(MedicalRecordRepository medicalRecordRepo,
                                     AcuteUrticariaRecordRepository acuteRepo,
                                     ChronicUrticariaRecordRepository chronicRepo,
                                     PersonalMedicalHistoryRepository selfHistoryRepo,
                                     MedicalVisitRepository visitRepo,
                                     PatientRepository patientRepo,
                                     AllergyOnsetContextRepository allergyRepo,
                                     PreviousDiseaseEpisodeRepository previousEpisodesRepo,
                                     InfectionStatusRepository infectionRepo) {
        this.medicalRecordRepo = medicalRecordRepo;
        this.acuteRepo = acuteRepo;
        this.chronicRepo = chronicRepo;
        this.selfHistoryRepo = selfHistoryRepo;
        this.visitRepo = visitRepo;
        this.patientRepo = patientRepo;
        this.allergyRepo = allergyRepo;
        this.previousEpisodesRepo = previousEpisodesRepo;
        this.infectionRepo = infectionRepo;
    }

    /** MEDICAL_RECORDS_CREATE_MEDICAL_RECORD - Creates a patient medical record, derives its CAP or MAN type using the six-week classification threshold, and initializes the matching empty subtype. */
    @Override
    @Transactional
    public MedicalRecordResponse createMedicalRecord(CreateMedicalRecordRequest req) {
        Long patientId = req.getPatientId();
        if (!patientRepo.existsById(patientId)) {
            throw new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND);
        }

        String type = req.getLoaiBenhAn();
        if (!VALID_TYPES.contains(type)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Loại bệnh án phải là cấp tính hoặc mạn tính");
        }

        if (medicalRecordRepo.existsByPatientIdAndStatusNotIn(patientId, TERMINAL_STATUSES)) {
            throw new AppException(ErrorCode.PATIENT_ALREADY_HAS_ACTIVE_RECORD);
        }

        validateFamilyHistory(req.getTienSuGiaDinh(), req.getTienSuGiaDinhGhiRo());
        if (req.getKetQuaDieuTriBaoHiem() != null && !VALID_TREATMENT_OUTCOMES.contains(req.getKetQuaDieuTriBaoHiem())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Kết quả điều trị bảo hiểm không hợp lệ");
        }

        MedicalRecord record = MedicalRecord.builder()
                .patientId(patientId)
                .medicalRecordType(type)
                .status(req.getTrangThai() != null ? req.getTrangThai() : "draft")
                .referringFacilityDiagnosis(req.getChanDoanTuyenTruoc())
                .initialClinicDiagnosis(req.getChanDoanBanDauPhongKham())
                .onsetDurationWeeks(req.getThoiGianKhoiPhatTuan())
                .firstVisitAt(parseOffsetDateTime(req.getThoiDiemKhamLanDau()))
                .outpatientTreatmentStartDate(parseLocalDate(req.getNgayBatDauDieuTriNgoaiTru()))
                .outpatientTreatmentEndDate(parseLocalDate(req.getNgayKetThucDieuTriNgoaiTru()))
                .insuranceTreatmentOutcome(req.getKetQuaDieuTriBaoHiem())
                .familyHistory(req.getTienSuGiaDinh())
                .familyHistoryDescription(req.getTienSuGiaDinhGhiRo())
                .treatedBeforeVisit(req.getDaDieuTriTruocKham())
                .build();

        record = medicalRecordRepo.saveAndFlush(record);

        if ("CAP".equals(type)) {
            AcuteUrticariaRecord acute = AcuteUrticariaRecord.builder()
                    .medicalRecordId(record.getMedicalRecordId())
                    .updatedAt(OffsetDateTime.now())
                    .build();
            acuteRepo.saveAndFlush(acute);
        } else {
            ChronicUrticariaRecord chronic = ChronicUrticariaRecord.builder()
                    .medicalRecordId(record.getMedicalRecordId())
                    .build();
            chronicRepo.saveAndFlush(chronic);
        }

        log.info("Created medical record {} type={} for patient={}", record.getMedicalRecordId(), type, patientId);
        return MedicalRecordResponse.from(record);
    }

    /** MEDICAL_RECORDS_LIST_MEDICAL_RECORDS - Returns a paginated medical-record list with optional patient, record-type, and status filters. */
    @Override
    @Transactional(readOnly = true)
    public Page<MedicalRecordResponse> listMedicalRecords(String patientIdStr, String loaiBenhAn, String trangThai, int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "page must be >= 1 and size must be between 1 and 100");
        }
        Long patientId = patientIdStr != null ? parseLong(patientIdStr, ErrorCode.INVALID_PARAMETER_VALUE) : null;

        if (loaiBenhAn != null && !VALID_TYPES.contains(loaiBenhAn)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Loại bệnh án phải là cấp tính hoặc mạn tính");
        }
        if (trangThai != null && !VALID_STATUSES.contains(trangThai)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Trạng thái không hợp lệ");
        }

        return medicalRecordRepo.findFiltered(patientId, loaiBenhAn, trangThai, PageRequest.of(page - 1, size))
                .map(r -> {
                    String hoTen = null;
                    if (r.getPatient() != null && r.getPatient().getPerson() != null) {
                        hoTen = r.getPatient().getPerson().getFullName();
                    }
                    return MedicalRecordResponse.fromWithName(r, hoTen);
                });
    }

    /** MEDICAL_RECORDS_GET_MEDICAL_RECORD - Returns the medical-record fields, CAP or MAN subtype, diagnosis, personal history, allergy context, and the applicable previous-episodes or infection-status context. */
    @Override
    @Transactional(readOnly = true)
    public MedicalRecordDetailResponse getMedicalRecord(String idStr) {
        Long id = parseLong(idStr, ErrorCode.MEDICAL_RECORD_NOT_FOUND);
        MedicalRecord record = medicalRecordRepo.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

        checkPatientAccess(record.getPatientId());

        MedicalRecordResponse recordResp = MedicalRecordResponse.from(record);

        Object diagnosis = null;
        if ("CAP".equals(record.getMedicalRecordType())) {
            diagnosis = acuteRepo.findById(id).map(AcuteDiagnosisResponse::from).orElse(null);
        } else {
            diagnosis = chronicRepo.findById(id).map(ChronicDiagnosisResponse::from).orElse(null);
        }

        SelfHistoryResponse selfHistory = selfHistoryRepo.findByMedicalRecordId(id)
                .map(SelfHistoryResponse::from).orElse(null);

        return MedicalRecordDetailResponse.builder()
                .record(recordResp)
                .diagnosis(diagnosis)
                .selfHistory(selfHistory)
                .allergyContext(allergyRepo.findByMedicalRecordId(id).map(AllergyContextResponse::from).orElse(null))
                .previousEpisodes(previousEpisodesRepo.findByMedicalRecordId(id).map(PreviousEpisodesResponse::from).orElse(null))
                .infectionStatus(infectionRepo.findByMedicalRecordId(id).map(InfectionStatusResponse::from).orElse(null))
                .build();
    }

    /** MEDICAL_RECORDS_UPDATE_MEDICAL_RECORD - Updates administrative and care-direction fields on the medical-record record without changing its clinical subtype data. */
    @Override
    @Transactional
    public MedicalRecordResponse updateMedicalRecord(String idStr, UpdateMedicalRecordRequest req) {
        Long id = parseLong(idStr, ErrorCode.MEDICAL_RECORD_NOT_FOUND);
        MedicalRecord record = medicalRecordRepo.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

        if (req.getTrangThai() != null) {
            if (!VALID_STATUSES.contains(req.getTrangThai())) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Trạng thái không hợp lệ");
            }
            record.setStatus(req.getTrangThai());
        }
        if (req.getChanDoanTuyenTruoc() != null) record.setReferringFacilityDiagnosis(req.getChanDoanTuyenTruoc());
        if (req.getChanDoanBanDauPhongKham() != null) record.setInitialClinicDiagnosis(req.getChanDoanBanDauPhongKham());
        if (req.getThoiGianKhoiPhatTuan() != null) record.setOnsetDurationWeeks(req.getThoiGianKhoiPhatTuan());
        if (req.getThoiDiemKhamLanDau() != null) record.setFirstVisitAt(parseOffsetDateTime(req.getThoiDiemKhamLanDau()));
        if (req.getNgayBatDauDieuTriNgoaiTru() != null) record.setOutpatientTreatmentStartDate(parseLocalDate(req.getNgayBatDauDieuTriNgoaiTru()));
        if (req.getNgayKetThucDieuTriNgoaiTru() != null) record.setOutpatientTreatmentEndDate(parseLocalDate(req.getNgayKetThucDieuTriNgoaiTru()));
        if (req.getKetQuaDieuTriBaoHiem() != null) {
            if (!VALID_TREATMENT_OUTCOMES.contains(req.getKetQuaDieuTriBaoHiem())) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Kết quả điều trị bảo hiểm không hợp lệ");
            }
            record.setInsuranceTreatmentOutcome(req.getKetQuaDieuTriBaoHiem());
        }
        if (req.getTienSuGiaDinh() != null || req.getTienSuGiaDinhGhiRo() != null) {
            String familyHistory = req.getTienSuGiaDinh() != null ? req.getTienSuGiaDinh() : record.getFamilyHistory();
            String familyHistoryDesc = req.getTienSuGiaDinhGhiRo() != null ? req.getTienSuGiaDinhGhiRo() : record.getFamilyHistoryDescription();
            validateFamilyHistory(familyHistory, familyHistoryDesc);
            record.setFamilyHistory(familyHistory);
            record.setFamilyHistoryDescription(familyHistoryDesc);
        }
        if (req.getDaDieuTriTruocKham() != null) record.setTreatedBeforeVisit(req.getDaDieuTriTruocKham());

        record = medicalRecordRepo.saveAndFlush(record);
        log.info("Updated medical record {}", id);
        return MedicalRecordResponse.from(record);
    }

    /** MEDICAL_RECORDS_DELETE_MEDICAL_RECORD - Deletes a medical record only when it has no dependent data such as exams, prescriptions, or files restricted by foreign keys. */
    @Override
    @Transactional
    public void deleteMedicalRecord(String idStr) {
        Long id = parseLong(idStr, ErrorCode.MEDICAL_RECORD_NOT_FOUND);
        MedicalRecord record = medicalRecordRepo.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

        try {
            selfHistoryRepo.findByMedicalRecordId(id).ifPresent(selfHistoryRepo::delete);
            allergyRepo.findByMedicalRecordId(id).ifPresent(allergyRepo::delete);
            previousEpisodesRepo.findByMedicalRecordId(id).ifPresent(previousEpisodesRepo::delete);
            infectionRepo.findByMedicalRecordId(id).ifPresent(infectionRepo::delete);

            if ("CAP".equals(record.getMedicalRecordType())) {
                acuteRepo.findById(id).ifPresent(acuteRepo::delete);
            } else {
                chronicRepo.findById(id).ifPresent(chronicRepo::delete);
            }

            medicalRecordRepo.delete(record);
            medicalRecordRepo.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new AppException(ErrorCode.MEDICAL_RECORD_HAS_CHILD_DATA);
        }

        log.info("Deleted medical record {}", id);
    }

    /** MEDICAL_RECORDS_GET_PATIENT_RECORD_HISTORY - Returns the exam history associated with the specified patient. */
    @Override
    @Transactional(readOnly = true)
    public List<ExamHistoryResponse> getPatientRecordHistory(String patientIdStr) {
        Long patientId = parseLong(patientIdStr, ErrorCode.USER_ACCOUNT_NOT_FOUND);
        if (!patientRepo.existsById(patientId)) {
            throw new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND);
        }

        checkPatientAccess(patientId);

        return visitRepo.findByPatientIdOrderByVisitDateDesc(patientId).stream()
                .map(ExamHistoryResponse::from)
                .toList();
    }

    /** MEDICAL_RECORDS_UPSERT_SELF_HISTORY - Creates or updates a patient's record-level history, including atopic, thyroid, autoimmune, allergy, anaphylaxis, chronic infection, and other disease history. */
    @Override
    @Transactional
    public SelfHistoryResponse upsertSelfHistory(UpsertSelfHistoryRequest req) {
        if (!medicalRecordRepo.existsById(req.getRecordId())) {
            throw new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND);
        }

        validateTriState(req.getTienSuCoDia(), "tien_su_co_dia");
        validateTriState(req.getTienSuDiUng(), "tien_su_di_ung");
        validateBooleanDetail(req.getTienSuTuyenGiap(), req.getTienSuTuyenGiapGhiRo(), "tien_su_tuyen_giap");
        validateBooleanDetail(req.getTienSuTuMien(), req.getTienSuTuMienGhiRo(), "tien_su_tu_mien");
        validateBooleanDetail(req.getTienSuPhanVe(), req.getTienSuPhanVeGhiRo(), "tien_su_phan_ve");
        validateBooleanDetail(req.getTienSuViemNhiemMan(), req.getTienSuViemNhiemManGhiRo(), "tien_su_viem_nhiem_man");
        validateBooleanDetail(req.getTienSuBenhKhac(), req.getTienSuBenhKhacGhiRo(), "tien_su_benh_khac");

        boolean isNew = false;
        PersonalMedicalHistory history = selfHistoryRepo.findByMedicalRecordId(req.getRecordId())
                .orElse(null);
        if (history == null) {
            isNew = true;
            history = PersonalMedicalHistory.builder().medicalRecordId(req.getRecordId()).build();
        }

        history.setAtopicHistory(req.getTienSuCoDia());
        history.setAtopicDermatitis(req.getCoDiaViemDaCoDia());
        history.setAsthma(req.getCoDiaHen());
        history.setAllergicRhinitis(req.getCoDiaViemMuiDiUng());
        history.setOtherAtopicConditions(req.getCoDiaKhac());
        history.setOtherAtopicConditionsDescription(req.getCoDiaKhacGhiRo());
        history.setThyroidHistory(req.getTienSuTuyenGiap());
        history.setThyroidHistoryDescription(req.getTienSuTuyenGiapGhiRo());
        history.setAutoimmuneHistory(req.getTienSuTuMien());
        history.setAutoimmuneHistoryDescription(req.getTienSuTuMienGhiRo());
        history.setAllergyHistory(req.getTienSuDiUng());
        history.setMedicationAllergy(req.getDiUngThuoc());
        history.setMedicationAllergyDescription(req.getDiUngThuocGhiRo());
        history.setFoodAllergy(req.getDiUngThucAn());
        history.setFoodAllergyDescription(req.getDiUngThucAnGhiRo());
        history.setOtherAllergy(req.getDiUngDiNguyenKhac());
        history.setOtherAllergyDescription(req.getDiUngDiNguyenKhacGhiRo());
        history.setAnaphylaxisHistory(req.getTienSuPhanVe());
        history.setAnaphylaxisHistoryDescription(req.getTienSuPhanVeGhiRo());
        history.setChronicInfectionHistory(req.getTienSuViemNhiemMan());
        history.setChronicInfectionHistoryDescription(req.getTienSuViemNhiemManGhiRo());
        history.setOtherMedicalHistory(req.getTienSuBenhKhac());
        history.setOtherMedicalHistoryDescription(req.getTienSuBenhKhacGhiRo());

        history = selfHistoryRepo.saveAndFlush(history);
        log.info("{} self history for record {}", isNew ? "Created" : "Updated", req.getRecordId());
        SelfHistoryResponse response = SelfHistoryResponse.from(history);
        response.setCreated(isNew);
        return response;
    }

    // ── Helper methods ──

    private void checkPatientAccess(Long patientId) {
        if (SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN")) {
            Long currentPersonId = SecurityUtils.getCurrentPersonId();
            if (!patientId.equals(currentPersonId)) {
                throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
            }
        }
    }

    private void validateFamilyHistory(String familyHistory, String familyHistoryDesc) {
        if (familyHistory != null && !VALID_FAMILY_HISTORY.contains(familyHistory)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tiền sử gia đình không hợp lệ");
        }
        if ("Co".equals(familyHistory) && (familyHistoryDesc == null || familyHistoryDesc.isBlank())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tiền sử gia đình ghi rõ bắt buộc khi tiền sử gia đình = Có");
        }
        if (!"Co".equals(familyHistory) && familyHistoryDesc != null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mô tả tiền sử gia đình phải để trống khi tiền sử gia đình không phải là Co");
        }
    }

    private void validateTriState(String value, String fieldName) {
        if (value != null && !VALID_TRI_STATE.contains(value)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    fieldName + " phải là một trong các giá trị: " + String.join(", ", VALID_TRI_STATE));
        }
    }

    private void validateBooleanDetail(Boolean flag, String detail, String fieldName) {
        if (Boolean.TRUE.equals(flag) && (detail == null || detail.isBlank())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, fieldName + "_ghi_ro là bắt buộc khi " + fieldName + "=true");
        }
        if (!Boolean.TRUE.equals(flag) && detail != null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, fieldName + "_ghi_ro phải để trống khi " + fieldName + " không phải true");
        }
    }

    private Long parseLong(String value, ErrorCode errorOnFail) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw new AppException(errorOnFail);
        }
    }

    private OffsetDateTime parseOffsetDateTime(String value) {
        if (value == null) return null;
        try {
            return OffsetDateTime.parse(value);
        } catch (Exception ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Định dạng thời gian không hợp lệ, phải là ISO 8601");
        }
    }

    private LocalDate parseLocalDate(String value) {
        if (value == null) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Định dạng ngày tháng không hợp lệ");
        }
    }

}
