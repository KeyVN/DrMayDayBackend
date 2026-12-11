package com.example.drmayday.features.medicalrecord.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.*;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.media.service.StorageService;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.ExamService;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordService;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.service.TemplateService;
import com.example.drmayday.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MedicalRecordServiceImpl implements MedicalRecordService {

    private static final Logger log = LoggerFactory.getLogger(MedicalRecordServiceImpl.class);
    private static final Set<String> VALID_TYPES = Set.of("CAP", "MAN");
    private static final Set<String> VALID_STATUSES = Set.of("draft", "pending", "in_progress", "completed", "cancelled");
    private static final Set<String> CREATE_ALLOWED_STATUSES = Set.of("draft", "pending");
    private static final Set<String> TERMINAL_STATUSES = Set.of("completed", "cancelled");
    private static final Set<String> VALID_FAMILY_HISTORY = Set.of("Co", "Khong", "Khong ro");
    private static final Set<String> VALID_TREATMENT_OUTCOMES = Set.of("Khoi benh", "Do", "Khong do", "Nang hon", "Chet", "Bien chung");
    private static final Set<String> VALID_TRI_STATE = Set.of("CO", "KHONG", "KHONG_RO");
    private static final Set<String> ONSET_DATE_QUESTION_IDS = Set.of("q-onset-date", "q-acute-onset-date");
    private static final Set<String> DOCTOR_DIAGNOSIS_QUESTION_IDS = Set.of("q-doctor-diagnosis", "q-acute-doctor-diagnosis");
    private static final String DEFAULT_CHRONIC_TEMPLATE_ID = "tmpl-urticaria-v1";
    private static final String DEFAULT_ACUTE_TEMPLATE_ID = "tmpl-urticaria-acute-v1";
    private static final int MAX_PAGE_LIMIT = 100;

    private final MedicalRecordRepository medicalRecordRepo;
    private final AcuteUrticariaRecordRepository acuteRepo;
    private final ChronicUrticariaRecordRepository chronicRepo;
    private final PersonalMedicalHistoryRepository selfHistoryRepo;
    private final MedicalVisitRepository visitRepo;
    private final PatientRepository patientRepo;
    private final AllergyOnsetContextRepository allergyRepo;
    private final PreviousDiseaseEpisodeRepository previousEpisodesRepo;
    private final InfectionStatusRepository infectionRepo;
    private final ClassifyQuestionRepository classifyQuestionRepository;
    private final ClassifyQuestionOptionRepository classifyQuestionOptionRepository;
    private final FormTemplateRepository formTemplateRepository;
    private final FormSectionRepository formSectionRepository;
    private final FormQuestionRepository formQuestionRepository;
    private final FormQuestionOptionRepository formQuestionOptionRepository;
    private final MedicalRecordAnswerRepository medicalRecordAnswerRepository;
    private final AnswerImageRepository answerImageRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserAccountRepository userAccountRepository;
    private final EmployeeRepository employeeRepository;
    private final TemplateService templateService;
    private final ExamService examService;
    private final StorageService storageService;

    public MedicalRecordServiceImpl(MedicalRecordRepository medicalRecordRepo,
                                    AcuteUrticariaRecordRepository acuteRepo,
                                    ChronicUrticariaRecordRepository chronicRepo,
                                    PersonalMedicalHistoryRepository selfHistoryRepo,
                                    MedicalVisitRepository visitRepo,
                                    PatientRepository patientRepo,
                                    AllergyOnsetContextRepository allergyRepo,
                                    PreviousDiseaseEpisodeRepository previousEpisodesRepo,
                                    InfectionStatusRepository infectionRepo,
                                    ClassifyQuestionRepository classifyQuestionRepository,
                                    ClassifyQuestionOptionRepository classifyQuestionOptionRepository,
                                    FormTemplateRepository formTemplateRepository,
                                    FormSectionRepository formSectionRepository,
                                    FormQuestionRepository formQuestionRepository,
                                    FormQuestionOptionRepository formQuestionOptionRepository,
                                    MedicalRecordAnswerRepository medicalRecordAnswerRepository,
                                    AnswerImageRepository answerImageRepository,
                                    AttachmentRepository attachmentRepository,
                                    UserAccountRepository userAccountRepository,
                                    EmployeeRepository employeeRepository,
                                    TemplateService templateService,
                                    ExamService examService,
                                    StorageService storageService) {
        this.medicalRecordRepo = medicalRecordRepo;
        this.acuteRepo = acuteRepo;
        this.chronicRepo = chronicRepo;
        this.selfHistoryRepo = selfHistoryRepo;
        this.visitRepo = visitRepo;
        this.patientRepo = patientRepo;
        this.allergyRepo = allergyRepo;
        this.previousEpisodesRepo = previousEpisodesRepo;
        this.infectionRepo = infectionRepo;
        this.classifyQuestionRepository = classifyQuestionRepository;
        this.classifyQuestionOptionRepository = classifyQuestionOptionRepository;
        this.formTemplateRepository = formTemplateRepository;
        this.formSectionRepository = formSectionRepository;
        this.formQuestionRepository = formQuestionRepository;
        this.formQuestionOptionRepository = formQuestionOptionRepository;
        this.medicalRecordAnswerRepository = medicalRecordAnswerRepository;
        this.answerImageRepository = answerImageRepository;
        this.attachmentRepository = attachmentRepository;
        this.userAccountRepository = userAccountRepository;
        this.employeeRepository = employeeRepository;
        this.templateService = templateService;
        this.examService = examService;
        this.storageService = storageService;
    }

    /** MEDICAL_RECORDS_CREATE_MEDICAL_RECORD - Creates a patient medical record, derives its CAP or MAN type using the six-week classification threshold, and initializes the matching empty subtype. */
    @Override
    @Transactional
    public MedicalRecordResponse createMedicalRecord(CreateMedicalRecordRequest req) {
        Long patientId = req.getPatientId();
        if (isPatientCaller() && !patientId.equals(SecurityUtils.getCurrentPersonId())) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    "Không có quyền tạo hồ sơ bệnh án cho người khác");
        }
        if (!patientRepo.existsById(patientId)) {
            throw new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND);
        }

        String type = req.getLoaiBenhAn();
        if (!VALID_TYPES.contains(type)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Loại bệnh án phải là cấp tính hoặc mạn tính");
        }

        String initialStatus = req.getTrangThai() != null ? trimToNull(req.getTrangThai()) : "draft";
        if (initialStatus == null || !CREATE_ALLOWED_STATUSES.contains(initialStatus)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Trạng thái khởi tạo hồ sơ chỉ chấp nhận draft hoặc pending");
        }
        if (req.getThoiGianKhoiPhatTuan() != null && req.getThoiGianKhoiPhatTuan().signum() < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Thời gian khởi phát tuần không được âm");
        }

        LocalDate treatmentStart = parseLocalDate(req.getNgayBatDauDieuTriNgoaiTru());
        LocalDate treatmentEnd = parseLocalDate(req.getNgayKetThucDieuTriNgoaiTru());
        if (treatmentStart != null && treatmentEnd != null && treatmentEnd.isBefore(treatmentStart)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Ngày kết thúc điều trị ngoại trú không được trước ngày bắt đầu");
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
                .status(initialStatus)
                .referringFacilityDiagnosis(req.getChanDoanTuyenTruoc())
                .initialClinicDiagnosis(req.getChanDoanBanDauPhongKham())
                .onsetDurationWeeks(req.getThoiGianKhoiPhatTuan())
                .firstVisitAt(parseOffsetDateTime(req.getThoiDiemKhamLanDau()))
                .outpatientTreatmentStartDate(treatmentStart)
                .outpatientTreatmentEndDate(treatmentEnd)
                .insuranceTreatmentOutcome(req.getKetQuaDieuTriBaoHiem())
                .familyHistory(req.getTienSuGiaDinh())
                .familyHistoryDescription(req.getTienSuGiaDinhGhiRo())
                .treatedBeforeVisit(req.getDaDieuTriTruocKham())
                .build();

        record = medicalRecordRepo.saveAndFlush(record);
        createSubtypeBridgeRecord(record.getMedicalRecordId(), type, OffsetDateTime.now());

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
        MedicalRecord record = medicalRecordRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

        checkLegacyRecordWriteAccess(record);
        if (TERMINAL_STATUSES.contains(record.getStatus())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã hoàn tất hoặc đã hủy, không thể cập nhật");
        }

        if (req.getTrangThai() != null) {
            if (!VALID_STATUSES.contains(req.getTrangThai())) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Trạng thái không hợp lệ");
            }
            validateLegacyStatusTransition(record.getStatus(), req.getTrangThai());
            record.setStatus(req.getTrangThai());
            if ("completed".equals(req.getTrangThai()) && record.getCompletedAt() == null) {
                record.setCompletedAt(OffsetDateTime.now());
            }
        }
        if (req.getThoiGianKhoiPhatTuan() != null && req.getThoiGianKhoiPhatTuan().signum() < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Thời gian khởi phát tuần không được âm");
        }
        if (req.getChanDoanTuyenTruoc() != null) record.setReferringFacilityDiagnosis(req.getChanDoanTuyenTruoc());
        if (req.getChanDoanBanDauPhongKham() != null) record.setInitialClinicDiagnosis(req.getChanDoanBanDauPhongKham());
        if (req.getThoiGianKhoiPhatTuan() != null) record.setOnsetDurationWeeks(req.getThoiGianKhoiPhatTuan());
        if (req.getThoiDiemKhamLanDau() != null) record.setFirstVisitAt(parseOffsetDateTime(req.getThoiDiemKhamLanDau()));
        if (req.getNgayBatDauDieuTriNgoaiTru() != null) record.setOutpatientTreatmentStartDate(parseLocalDate(req.getNgayBatDauDieuTriNgoaiTru()));
        if (req.getNgayKetThucDieuTriNgoaiTru() != null) record.setOutpatientTreatmentEndDate(parseLocalDate(req.getNgayKetThucDieuTriNgoaiTru()));
        if (record.getOutpatientTreatmentStartDate() != null
                && record.getOutpatientTreatmentEndDate() != null
                && record.getOutpatientTreatmentEndDate().isBefore(record.getOutpatientTreatmentStartDate())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Ngày kết thúc điều trị ngoại trú không được trước ngày bắt đầu");
        }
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
        MedicalRecord record = medicalRecordRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

        checkLegacyRecordWriteAccess(record);
        if (!CREATE_ALLOWED_STATUSES.contains(record.getStatus())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Chỉ được xóa hồ sơ bệnh án ở trạng thái nháp hoặc chờ khám");
        }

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

    // ── Slide Bridge APIs (medrec01..medrec13) ──

    @Override
    @Transactional(readOnly = true)
    public List<ClassifyQuestionResponse> getClassifyQuestions() {
        List<ClassifyQuestion> questions = classifyQuestionRepository
                .findByActiveTrueOrderByDisplayOrderAscClassifyQuestionIdAsc();
        if (questions.isEmpty()) {
            return List.of();
        }

        List<String> questionIds = questions.stream()
                .map(ClassifyQuestion::getClassifyQuestionId)
                .toList();
        Map<String, List<ClassifyQuestionResponse.OptionResponse>> optionsByQuestion =
                classifyQuestionOptionRepository
                        .findByClassifyQuestionIdInOrderByDisplayOrderAscClassifyOptionIdAsc(questionIds)
                        .stream()
                        .collect(Collectors.groupingBy(
                                ClassifyQuestionOption::getClassifyQuestionId,
                                LinkedHashMap::new,
                                Collectors.mapping(opt -> ClassifyQuestionResponse.OptionResponse.builder()
                                        .id(opt.getClassifyOptionId())
                                        .optionValue(opt.getOptionValue())
                                        .optionLabel(opt.getOptionLabel())
                                        .templateId(opt.getTargetTemplateId())
                                        .build(), Collectors.toList())));

        return questions.stream()
                .map(q -> ClassifyQuestionResponse.builder()
                        .id(q.getClassifyQuestionId())
                        .questionText(q.getQuestionText())
                        .order(q.getDisplayOrder())
                        .templateId(q.getDefaultTemplateId())
                        .options(optionsByQuestion.getOrDefault(q.getClassifyQuestionId(), List.of()))
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ClassifyTemplateResponse classifyTemplate(ClassifyTemplateRequest req) {
        List<ClassifyQuestion> questions = classifyQuestionRepository
                .findByActiveTrueOrderByDisplayOrderAscClassifyQuestionIdAsc();
        List<ClassifyQuestionOption> options = questions.isEmpty()
                ? List.of()
                : classifyQuestionOptionRepository.findByClassifyQuestionIdInOrderByDisplayOrderAscClassifyOptionIdAsc(
                        questions.stream().map(ClassifyQuestion::getClassifyQuestionId).toList());

        ClassifyQuestionOption bestOption = selectBestClassifyOption(req, options);
        String targetTemplateId = resolveClassifyTargetTemplateId(bestOption, questions);
        FormTemplate template = formTemplateRepository.findByTemplateId(targetTemplateId)
                .filter(t -> Boolean.TRUE.equals(t.getActive()))
                .orElseGet(() -> formTemplateRepository.findByTemplateId(DEFAULT_CHRONIC_TEMPLATE_ID)
                        .filter(t -> Boolean.TRUE.equals(t.getActive()))
                        .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                                "Không tìm thấy biểu mẫu phân loại phù hợp")));

        String reason = bestOption != null
                ? "Phù hợp với lựa chọn: " + bestOption.getOptionLabel()
                : "Mẫu phiếu khám tiêu chuẩn cho triệu chứng da liễu/mề đay.";

        return ClassifyTemplateResponse.builder()
                .templateId(template.getTemplateId())
                .templateName(template.getName())
                .reason(reason)
                .build();
    }

    @Override
    @Transactional
    public SlideMedicalRecordDetailResponse createSlideMedicalRecord(SlideCreateMedicalRecordRequest req) {
        if (req == null || isBlank(req.getTemplateId())) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu template_id");
        }

        Long patientId = resolvePatientIdForSlideCreate(req.getPatientId());
        String templateId = req.getTemplateId().trim();
        FormTemplate template = formTemplateRepository.findByTemplateId(templateId)
                .filter(t -> Boolean.TRUE.equals(t.getActive()))
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy biểu mẫu đang hoạt động: " + templateId));

        String status = isBlank(req.getStatus()) ? "pending" : req.getStatus().trim();
        if (!CREATE_ALLOWED_STATUSES.contains(status)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Trạng thái khởi tạo hồ sơ chỉ chấp nhận draft hoặc pending");
        }

        if (medicalRecordRepo.existsByPatientIdAndStatusNotIn(patientId, TERMINAL_STATUSES)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Bệnh nhân đã có hồ sơ bệnh án đang hoạt động");
        }

        List<SlideCreateMedicalRecordRequest.AnswerItem> incomingAnswers =
                req.getAnswers() != null ? req.getAnswers() : List.of();
        Map<String, SlideCreateMedicalRecordRequest.AnswerItem> deduplicatedAnswers =
                validateAndDeduplicateAnswers(template.getTemplateId(), incomingAnswers, isPatientCaller());

        OffsetDateTime now = OffsetDateTime.now();
        MedicalRecord record = MedicalRecord.builder()
                .patientId(patientId)
                .medicalRecordType(template.getMedicalRecordType())
                .templateId(template.getTemplateId())
                .status(status)
                .createdAt(now)
                .updatedAt(now)
                .build();
        applyBestEffortCoreFieldSync(record, deduplicatedAnswers.values());
        record = medicalRecordRepo.saveAndFlush(record);

        createSubtypeBridgeRecord(record.getMedicalRecordId(), template.getMedicalRecordType(), now);

        List<MedicalRecordAnswer> savedAnswers = List.of();
        if (!deduplicatedAnswers.isEmpty()) {
            List<MedicalRecordAnswer> entities = new ArrayList<>(deduplicatedAnswers.size());
            for (SlideCreateMedicalRecordRequest.AnswerItem item : deduplicatedAnswers.values()) {
                entities.add(MedicalRecordAnswer.builder()
                        .medicalRecordId(record.getMedicalRecordId())
                        .questionId(item.getQuestionId().trim())
                        .questionOptionId(trimToNull(item.getQuestionOptionId()))
                        .answerText(item.getAnswerText())
                        .answerValue(item.getAnswerValue())
                        .createdAt(now)
                        .updatedAt(now)
                        .build());
            }
            savedAnswers = medicalRecordAnswerRepository.saveAllAndFlush(entities);
        }

        Long draftOwnerAccountId = isPatientCaller()
                ? SecurityUtils.getCurrentUserId()
                : userAccountRepository.findByPerson_PersonId(patientId)
                        .map(UserAccount::getAccountId)
                        .orElse(null);
        Set<String> keepDraftQuestionIds = resolveKeepDraftQuestionIds(
                template.getTemplateId(), deduplicatedAnswers.keySet());
        claimOrStripDraftAnswerImages(record.getMedicalRecordId(), draftOwnerAccountId, keepDraftQuestionIds);

        return buildSlideDetail(record, template, savedAnswers);
    }

    @Override
    @Transactional(readOnly = true)
    public SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> getMySlideMedicalRecords(
            String status, int page, int limit) {
        validateSlidePagination(page, limit);
        String normalizedStatus = validateOptionalSlideStatus(status);
        Long patientId = SecurityUtils.getCurrentPersonId();

        Page<MedicalRecord> recordPage = medicalRecordRepo.findByPatientForSlide(
                patientId, normalizedStatus, PageRequest.of(page - 1, limit));
        return toSlidePaginatedSummary(recordPage, page, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> listSlideMedicalRecords(
            String status, String patientIdFilter, String assignedDoctorIdFilter, int page, int limit) {
        validateSlidePagination(page, limit);
        String normalizedStatus = validateOptionalSlideStatus(status);
        Long resolvedDoctorPersonId = resolveAssignedDoctorQueryFilter(assignedDoctorIdFilter);

        String patientKeyword = trimToNull(patientIdFilter);
        Long resolvedPatientId = null;
        if (patientKeyword != null) {
            Long parsedPatient = tryParsePositiveLong(patientKeyword);
            if (parsedPatient != null) {
                resolvedPatientId = resolvePatientQueryId(parsedPatient);
            }
        }

        Page<MedicalRecord> recordPage = medicalRecordRepo.findQueueForSlide(
                normalizedStatus, resolvedDoctorPersonId, patientKeyword, resolvedPatientId,
                PageRequest.of(page - 1, limit));
        return toSlidePaginatedSummary(recordPage, page, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public SlideMedicalRecordSummaryResponse getSlideMedicalRecordSummary(String idStr) {
        Long id = parseSlideRecordId(idStr);
        MedicalRecord record = medicalRecordRepo.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + id));
        checkSlideReadAccess(record);
        return buildSlideSummary(record, null);
    }

    @Override
    @Transactional(readOnly = true)
    public SlideMedicalRecordDetailResponse getSlideMedicalRecordDetail(String idStr) {
        Long id = parseSlideRecordId(idStr);
        MedicalRecord record = medicalRecordRepo.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + id));
        checkSlideReadAccess(record);
        List<MedicalRecordAnswer> answers = medicalRecordAnswerRepository.findByMedicalRecordIdOrderByAnswerIdAsc(id);
        return buildSlideDetail(record, record.getFormTemplate(), answers);
    }

    @Override
    @Transactional
    public SlideMedicalRecordDetailResponse upsertSlideAnswers(String idStr, SlideUpsertAnswersRequest req) {
        Long id = parseSlideRecordId(idStr);
        MedicalRecord record = medicalRecordRepo.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + id));

        boolean isPatient = isPatientCaller();
        checkSlideWriteAuthorization(record, isPatient);

        if (TERMINAL_STATUSES.contains(record.getStatus())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ đã hoàn tất hoặc đã hủy, không thể chỉnh sửa câu trả lời");
        }
        if (req == null || req.getAnswers() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu danh sách câu trả lời");
        }

        String effectiveTemplateId = resolveEffectiveTemplateId(record);
        if (!req.getAnswers().isEmpty()) {
            Map<String, SlideCreateMedicalRecordRequest.AnswerItem> incomingMap =
                    validateAndDeduplicateAnswers(effectiveTemplateId, req.getAnswers(), isPatient);

            Map<String, MedicalRecordAnswer> existingByQuestion = medicalRecordAnswerRepository
                    .findByMedicalRecordIdOrderByAnswerIdAsc(id)
                    .stream()
                    .collect(Collectors.toMap(
                            MedicalRecordAnswer::getQuestionId,
                            Function.identity(),
                            (a, b) -> b,
                            LinkedHashMap::new));

            OffsetDateTime now = OffsetDateTime.now();
            List<MedicalRecordAnswer> toSave = new ArrayList<>(incomingMap.size());
            for (SlideCreateMedicalRecordRequest.AnswerItem item : incomingMap.values()) {
                String questionId = item.getQuestionId().trim();
                MedicalRecordAnswer entity = existingByQuestion.get(questionId);
                if (entity == null) {
                    entity = MedicalRecordAnswer.builder()
                            .medicalRecordId(id)
                            .questionId(questionId)
                            .createdAt(now)
                            .build();
                }
                entity.setQuestionOptionId(trimToNull(item.getQuestionOptionId()));
                entity.setAnswerText(item.getAnswerText());
                entity.setAnswerValue(item.getAnswerValue());
                entity.setUpdatedAt(now);
                toSave.add(entity);
            }
            medicalRecordAnswerRepository.saveAllAndFlush(toSave);

            applyBestEffortCoreFieldSync(record, incomingMap.values());
            record.setUpdatedAt(now);
            record = medicalRecordRepo.saveAndFlush(record);
        }

        List<MedicalRecordAnswer> allAnswers = medicalRecordAnswerRepository.findByMedicalRecordIdOrderByAnswerIdAsc(id);
        return buildSlideDetail(record, record.getFormTemplate(), allAnswers);
    }

    @Override
    @Transactional
    public SlideMedicalRecordSummaryResponse claimSlideMedicalRecord(String idStr) {
        Long id = parseSlideRecordId(idStr);
        MedicalRecord record = medicalRecordRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + id));

        if (!"pending".equals(record.getStatus())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án này đã được bác sĩ khác tiếp nhận hoặc không còn ở trạng thái chờ");
        }

        Long doctorPersonId = SecurityUtils.getCurrentPersonId();
        if (!employeeRepository.existsById(doctorPersonId)) {
            throw new AppException(ErrorCode.EMPLOYEE_PROFILE_NOT_FOUND);
        }

        OffsetDateTime now = OffsetDateTime.now();
        record.setStatus("in_progress");
        record.setAssignedDoctorId(doctorPersonId);
        if (record.getFirstVisitAt() == null) {
            record.setFirstVisitAt(now);
        }
        record.setUpdatedAt(now);
        record = medicalRecordRepo.saveAndFlush(record);

        examService.ensurePrimaryVisitBridge(record.getMedicalRecordId(), doctorPersonId);

        return buildSlideSummary(record, record.getFormTemplate());
    }

    @Override
    @Transactional
    public SlideMedicalRecordDetailResponse closeSlideMedicalRecord(String idStr, SlideCloseMedicalRecordRequest req) {
        Long id = parseSlideRecordId(idStr);
        MedicalRecord record = medicalRecordRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + id));

        Long doctorPersonId = SecurityUtils.getCurrentPersonId();
        if (record.getAssignedDoctorId() == null || !record.getAssignedDoctorId().equals(doctorPersonId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Chỉ bác sĩ phụ trách hồ sơ mới có quyền chốt hoặc hủy bệnh án");
        }

        if (TERMINAL_STATUSES.contains(record.getStatus())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã được chốt hoặc hủy trước đó");
        }

        String targetStatus = req != null ? trimToNull(req.getStatus()) : null;
        if (targetStatus == null || !TERMINAL_STATUSES.contains(targetStatus)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Trạng thái đóng hồ sơ chỉ chấp nhận completed hoặc cancelled");
        }

        String instructions = trimToNull(req.getInstructions());
        OffsetDateTime now = OffsetDateTime.now();
        record.setStatus(targetStatus);
        record.setInstructions(instructions);
        record.setCompletedAt("completed".equals(targetStatus) ? now : null);
        record.setUpdatedAt(now);
        record = medicalRecordRepo.saveAndFlush(record);

        visitRepo.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(record.getMedicalRecordId())
                .ifPresent(visit -> {
                    visit.setInstructions(instructions);
                    visitRepo.saveAndFlush(visit);
                });

        List<MedicalRecordAnswer> answers = medicalRecordAnswerRepository.findByMedicalRecordIdOrderByAnswerIdAsc(id);
        return buildSlideDetail(record, record.getFormTemplate(), answers);
    }

    // ── Helper methods ──

    private void createSubtypeBridgeRecord(Long recordId, String type, OffsetDateTime now) {
        if ("CAP".equals(type)) {
            acuteRepo.saveAndFlush(AcuteUrticariaRecord.builder()
                    .medicalRecordId(recordId)
                    .updatedAt(now)
                    .build());
        } else {
            chronicRepo.saveAndFlush(ChronicUrticariaRecord.builder()
                    .medicalRecordId(recordId)
                    .build());
        }
    }

    private ClassifyQuestionOption selectBestClassifyOption(
            ClassifyTemplateRequest req,
            List<ClassifyQuestionOption> options) {
        if (req == null || req.getAnswers() == null || req.getAnswers().isEmpty() || options.isEmpty()) {
            return null;
        }
        ClassifyQuestionOption best = null;
        for (ClassifyTemplateRequest.AnswerItem answer : req.getAnswers()) {
            if (answer == null) {
                continue;
            }
            String qId = trimToNull(answer.getQuestionId());
            String optId = trimToNull(answer.getOptionId());
            String optVal = trimToNull(answer.getOptionValue());

            for (ClassifyQuestionOption candidate : options) {
                if (qId != null && !qId.equals(candidate.getClassifyQuestionId())) {
                    continue;
                }
                boolean matches = (optId != null && optId.equals(candidate.getClassifyOptionId()))
                        || (optVal != null && optVal.equals(candidate.getOptionValue()));
                if (!matches || isBlank(candidate.getTargetTemplateId())) {
                    continue;
                }
                if (best == null || comparePriority(candidate.getPriority(), best.getPriority()) > 0) {
                    best = candidate;
                }
            }
        }
        return best;
    }

    private int comparePriority(Integer left, Integer right) {
        return Integer.compare(left != null ? left : 0, right != null ? right : 0);
    }

    private String resolveClassifyTargetTemplateId(
            ClassifyQuestionOption bestOption,
            List<ClassifyQuestion> questions) {
        if (bestOption != null && !isBlank(bestOption.getTargetTemplateId())) {
            return bestOption.getTargetTemplateId();
        }
        for (ClassifyQuestion question : questions) {
            if (!isBlank(question.getDefaultTemplateId())) {
                return question.getDefaultTemplateId();
            }
        }
        return DEFAULT_CHRONIC_TEMPLATE_ID;
    }

    private Long resolvePatientIdForSlideCreate(String rawPatientId) {
        if (isPatientCaller()) {
            Long currentPersonId = SecurityUtils.getCurrentPersonId();
            Long currentUserId = SecurityUtils.getCurrentUserId();
            String trimmed = trimToNull(rawPatientId);
            if (trimmed != null) {
                Long provided = tryParsePositiveLong(trimmed);
                if (provided == null || (!provided.equals(currentPersonId) && !provided.equals(currentUserId))) {
                    throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                            "Không có quyền tạo hồ sơ bệnh án cho bệnh nhân khác");
                }
            }
            if (!patientRepo.existsById(currentPersonId)) {
                throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân");
            }
            return currentPersonId;
        }

        String trimmed = trimToNull(rawPatientId);
        if (trimmed == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu patient_id");
        }
        Long parsed = tryParsePositiveLong(trimmed);
        if (parsed == null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "patient_id không hợp lệ: " + rawPatientId);
        }
        if (patientRepo.existsById(parsed)) {
            return parsed;
        }
        return userAccountRepository.findById(parsed)
                .map(UserAccount::getPerson)
                .map(Person::getPersonId)
                .filter(patientRepo::existsById)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh nhân: " + rawPatientId));
    }

    private Map<String, SlideCreateMedicalRecordRequest.AnswerItem> validateAndDeduplicateAnswers(
            String templateId,
            List<SlideCreateMedicalRecordRequest.AnswerItem> items,
            boolean isPatient) {
        if (items == null || items.isEmpty()) {
            return Map.of();
        }

        List<FormSection> sections = formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc(templateId);
        Map<String, FormSection> sectionMap = sections.stream()
                .collect(Collectors.toMap(FormSection::getSectionId, Function.identity(), (a, b) -> a));

        List<String> sectionIds = sections.stream().map(FormSection::getSectionId).toList();
        Map<String, FormQuestion> questionMap = sectionIds.isEmpty()
                ? Map.of()
                : formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(sectionIds).stream()
                        .collect(Collectors.toMap(FormQuestion::getQuestionId, Function.identity(), (a, b) -> a));

        Map<String, SlideCreateMedicalRecordRequest.AnswerItem> deduplicated = new LinkedHashMap<>();
        Set<String> questionIdsWithOption = new LinkedHashSet<>();

        for (SlideCreateMedicalRecordRequest.AnswerItem item : items) {
            if (item == null || isBlank(item.getQuestionId())) {
                throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu question_id trong câu trả lời");
            }
            String questionId = item.getQuestionId().trim();
            FormQuestion question = questionMap.get(questionId);
            if (question == null) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        "Câu hỏi không thuộc biểu mẫu: " + questionId);
            }
            FormSection section = sectionMap.get(question.getSectionId());
            if (isPatient && section != null && "doctor".equalsIgnoreCase(section.getFilledBy())) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Bệnh nhân không có quyền ghi câu hỏi thuộc phần đánh giá của bác sĩ");
            }
            if (!isBlank(item.getQuestionOptionId())) {
                questionIdsWithOption.add(questionId);
            }
            deduplicated.put(questionId, item);
        }

        if (!questionIdsWithOption.isEmpty()) {
            Map<String, FormQuestionOption> optionsById = formQuestionOptionRepository
                    .findByQuestionIdInOrderByDisplayOrderAsc(questionIdsWithOption)
                    .stream()
                    .collect(Collectors.toMap(FormQuestionOption::getOptionId, Function.identity(), (a, b) -> a));
            for (SlideCreateMedicalRecordRequest.AnswerItem item : deduplicated.values()) {
                String optionId = trimToNull(item.getQuestionOptionId());
                if (optionId != null) {
                    FormQuestionOption opt = optionsById.get(optionId);
                    if (opt == null || !opt.getQuestionId().equals(item.getQuestionId().trim())) {
                        throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                                "Tùy chọn câu trả lời không hợp lệ: " + optionId);
                    }
                }
            }
        }

        return deduplicated;
    }

    private void applyBestEffortCoreFieldSync(
            MedicalRecord record,
            Collection<SlideCreateMedicalRecordRequest.AnswerItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        for (SlideCreateMedicalRecordRequest.AnswerItem item : items) {
            if (item == null || isBlank(item.getQuestionId())) {
                continue;
            }
            String questionId = item.getQuestionId().trim();
            if (ONSET_DATE_QUESTION_IDS.contains(questionId)) {
                String rawDate = trimToNull(item.getAnswerValue()) != null
                        ? trimToNull(item.getAnswerValue())
                        : trimToNull(item.getAnswerText());
                if (rawDate != null) {
                    try {
                        LocalDate onsetDate = LocalDate.parse(rawDate);
                        LocalDate today = LocalDate.now();
                        if (!onsetDate.isAfter(today)) {
                            long days = ChronoUnit.DAYS.between(onsetDate, today);
                            BigDecimal weeks = BigDecimal.valueOf(days)
                                    .divide(BigDecimal.valueOf(7), 2, RoundingMode.HALF_UP);
                            record.setOnsetDurationWeeks(weeks);
                        }
                    } catch (Exception ex) {
                        log.debug("Skipping best-effort onset date sync for '{}': {}", rawDate, ex.getMessage());
                    }
                }
            } else if (DOCTOR_DIAGNOSIS_QUESTION_IDS.contains(questionId)) {
                String rawDiagnosis = trimToNull(item.getAnswerText()) != null
                        ? trimToNull(item.getAnswerText())
                        : trimToNull(item.getAnswerValue());
                if (rawDiagnosis != null) {
                    record.setInitialClinicDiagnosis(rawDiagnosis);
                }
            }
        }
    }

    private Set<String> resolveKeepDraftQuestionIds(String templateId, Set<String> submittedQuestionIds) {
        Set<String> keepIds = new LinkedHashSet<>(submittedQuestionIds);
        List<FormSection> sections = formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc(templateId);
        List<String> sectionIds = sections.stream().map(FormSection::getSectionId).toList();
        if (!sectionIds.isEmpty()) {
            for (FormQuestion question : formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(sectionIds)) {
                if ("image_upload".equalsIgnoreCase(question.getQuestionType())) {
                    keepIds.add(question.getQuestionId());
                }
            }
        }
        return keepIds;
    }

    private void checkLegacyRecordWriteAccess(MedicalRecord record) {
        if (SecurityUtils.hasRole("ADMIN") || SecurityUtils.hasRole("QUAN_TRI")) {
            return;
        }
        if (isPatientCaller()) {
            if (!record.getPatientId().equals(SecurityUtils.getCurrentPersonId())) {
                throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                        "Không có quyền chỉnh sửa hồ sơ bệnh án của người khác");
            }
            return;
        }
        if (SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("BAC_SI")) {
            if (record.getAssignedDoctorId() != null
                    && !record.getAssignedDoctorId().equals(SecurityUtils.getCurrentPersonId())) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Chỉ bác sĩ phụ trách hồ sơ mới có quyền cập nhật hồ sơ");
            }
            return;
        }
        throw new AppException(ErrorCode.SLIDE_FORBIDDEN, "Không có quyền thực hiện thao tác này");
    }

    private void validateLegacyStatusTransition(String currentStatus, String nextStatus) {
        if (currentStatus == null || currentStatus.equals(nextStatus)) {
            return;
        }
        if (TERMINAL_STATUSES.contains(currentStatus)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Hồ sơ bệnh án đã đóng");
        }
        if ("in_progress".equals(currentStatus) && ("draft".equals(nextStatus) || "pending".equals(nextStatus))) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Không thể chuyển ngược trạng thái hồ sơ đang khám về nháp hoặc chờ khám");
        }
    }

    private void claimOrStripDraftAnswerImages(Long recordId, Long accountId, Set<String> submittedQuestionIds) {
        if (accountId == null) {
            return;
        }
        List<AnswerImage> drafts = answerImageRepository
                .findByAccountIdAndMedicalRecordIdIsNullOrderByAnswerImageIdAsc(accountId);
        if (drafts.isEmpty()) {
            return;
        }

        List<AnswerImage> toClaim = new ArrayList<>();
        List<AnswerImage> toStrip = new ArrayList<>();
        Set<Long> attachmentIdsToClaim = new LinkedHashSet<>();

        for (AnswerImage draft : drafts) {
            if (submittedQuestionIds.contains(draft.getQuestionId())) {
                draft.setMedicalRecordId(recordId);
                toClaim.add(draft);
                if (draft.getAttachmentId() != null) {
                    attachmentIdsToClaim.add(draft.getAttachmentId());
                }
            } else {
                toStrip.add(draft);
            }
        }

        if (!toClaim.isEmpty()) {
            answerImageRepository.saveAll(toClaim);
        }
        if (!attachmentIdsToClaim.isEmpty()) {
            List<Attachment> attachments = attachmentRepository.findAllById(attachmentIdsToClaim);
            List<Attachment> updatedAttachments = new ArrayList<>();
            for (Attachment attachment : attachments) {
                if (attachment.getMedicalRecordId() == null) {
                    attachment.setMedicalRecordId(recordId);
                    updatedAttachments.add(attachment);
                }
            }
            if (!updatedAttachments.isEmpty()) {
                attachmentRepository.saveAll(updatedAttachments);
            }
        }
        if (!toStrip.isEmpty()) {
            answerImageRepository.deleteAll(toStrip);
        }
    }

    private SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> toSlidePaginatedSummary(
            Page<MedicalRecord> recordPage, int page, int limit) {
        List<MedicalRecord> content = recordPage.getContent();
        if (content.isEmpty()) {
            return SlidePaginatedResponse.<SlideMedicalRecordSummaryResponse>builder()
                    .items(List.of())
                    .page(page)
                    .limit(limit)
                    .totalRecords(recordPage.getTotalElements())
                    .totalPages(recordPage.getTotalPages())
                    .build();
        }

        Set<Long> doctorPersonIds = content.stream()
                .map(MedicalRecord::getAssignedDoctorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, UserAccount> doctorAccountsByPersonId = doctorPersonIds.isEmpty()
                ? Map.of()
                : userAccountRepository.findByPerson_PersonIdIn(doctorPersonIds).stream()
                        .filter(acc -> acc.getPerson() != null && acc.getPerson().getPersonId() != null)
                        .collect(Collectors.toMap(
                                acc -> acc.getPerson().getPersonId(),
                                Function.identity(),
                                (a, b) -> a));

        List<SlideMedicalRecordSummaryResponse> items = content.stream()
                .map(record -> toSlideSummaryResponse(record, record.getFormTemplate(), doctorAccountsByPersonId))
                .toList();

        return SlidePaginatedResponse.<SlideMedicalRecordSummaryResponse>builder()
                .items(items)
                .page(page)
                .limit(limit)
                .totalRecords(recordPage.getTotalElements())
                .totalPages(recordPage.getTotalPages())
                .build();
    }

    private SlideMedicalRecordSummaryResponse buildSlideSummary(MedicalRecord record, FormTemplate loadedTemplate) {
        Map<Long, UserAccount> doctorAccountMap = resolveSingleDoctorAccountMap(record.getAssignedDoctorId());
        FormTemplate effectiveFormTemplate = loadedTemplate != null ? loadedTemplate : record.getFormTemplate();
        if (effectiveFormTemplate == null && !isBlank(record.getTemplateId())) {
            effectiveFormTemplate = formTemplateRepository.findByTemplateId(record.getTemplateId()).orElse(null);
        }
        return toSlideSummaryResponse(record, effectiveFormTemplate, doctorAccountMap);
    }

    private SlideMedicalRecordDetailResponse buildSlideDetail(
            MedicalRecord record,
            FormTemplate loadedTemplate,
            List<MedicalRecordAnswer> storedAnswers) {
        String effectiveTemplateId = resolveEffectiveTemplateId(record);
        TemplateResponse templateResponse = resolveTemplateForDetail(effectiveTemplateId, record.getTemplateId() == null);

        Map<Long, UserAccount> doctorAccountMap = resolveSingleDoctorAccountMap(record.getAssignedDoctorId());
        FormTemplate effectiveFormTemplate = loadedTemplate != null ? loadedTemplate : record.getFormTemplate();
        SlideMedicalRecordSummaryResponse summary = toSlideSummaryResponse(record, effectiveFormTemplate, doctorAccountMap);
        if (templateResponse != null && !isBlank(templateResponse.getName())) {
            summary.setTemplateName(templateResponse.getName());
        }

        List<SlideMedicalRecordAnswerResponse> answerResponses = buildAnswerResponses(record.getMedicalRecordId(), storedAnswers);
        return SlideMedicalRecordDetailResponse.fromSummary(summary, templateResponse, answerResponses);
    }

    private TemplateResponse resolveTemplateForDetail(String effectiveTemplateId, boolean isLegacyFallback) {
        if (!isLegacyFallback) {
            return templateService.getTemplateById(effectiveTemplateId);
        }
        try {
            return templateService.getTemplateById(effectiveTemplateId);
        } catch (AppException ex) {
            log.debug("Legacy inferred template {} not found, returning detail without embedded template", effectiveTemplateId);
            return null;
        }
    }

    private List<SlideMedicalRecordAnswerResponse> buildAnswerResponses(
            Long recordId,
            List<MedicalRecordAnswer> storedAnswers) {
        Map<String, List<ImageAttachmentResponse>> attachmentsByQuestion = loadAttachmentsByQuestion(recordId);
        List<SlideMedicalRecordAnswerResponse> responses = new ArrayList<>();
        Set<String> seenQuestionIds = new LinkedHashSet<>();

        if (storedAnswers != null) {
            for (MedicalRecordAnswer ans : storedAnswers) {
                seenQuestionIds.add(ans.getQuestionId());
                OffsetDateTime updatedAt = ans.getUpdatedAt() != null ? ans.getUpdatedAt() : ans.getCreatedAt();
                responses.add(SlideMedicalRecordAnswerResponse.builder()
                        .id(ans.getAnswerId() != null ? String.valueOf(ans.getAnswerId()) : null)
                        .questionId(ans.getQuestionId())
                        .questionOptionId(ans.getQuestionOptionId())
                        .answerText(ans.getAnswerText())
                        .answerValue(ans.getAnswerValue())
                        .attachments(attachmentsByQuestion.getOrDefault(ans.getQuestionId(), List.of()))
                        .updatedAt(updatedAt)
                        .build());
            }
        }

        for (Map.Entry<String, List<ImageAttachmentResponse>> entry : attachmentsByQuestion.entrySet()) {
            if (!seenQuestionIds.contains(entry.getKey())) {
                responses.add(SlideMedicalRecordAnswerResponse.builder()
                        .questionId(entry.getKey())
                        .attachments(entry.getValue())
                        .build());
            }
        }

        return responses;
    }

    private Map<String, List<ImageAttachmentResponse>> loadAttachmentsByQuestion(Long recordId) {
        List<AnswerImage> links = answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(recordId);
        if (links.isEmpty()) {
            return Map.of();
        }
        Set<Long> attachmentIds = links.stream()
                .map(AnswerImage::getAttachmentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Attachment> attachmentMap = attachmentIds.isEmpty()
                ? Map.of()
                : attachmentRepository.findAllById(attachmentIds).stream()
                        .collect(Collectors.toMap(Attachment::getAttachmentId, Function.identity()));

        Map<String, List<ImageAttachmentResponse>> grouped = new LinkedHashMap<>();
        for (AnswerImage link : links) {
            Attachment attachment = attachmentMap.get(link.getAttachmentId());
            if (attachment == null) {
                continue;
            }
            grouped.computeIfAbsent(link.getQuestionId(), ignored -> new ArrayList<>())
                    .add(toImageAttachmentResponse(attachment));
        }
        return grouped;
    }

    private ImageAttachmentResponse toImageAttachmentResponse(Attachment attachment) {
        String idStr = String.valueOf(attachment.getAttachmentId());
        String resolvedUrl = storageService.resolvePublicUrl(
                attachment.getAttachmentId(), attachment.getUrl(), attachment.getStoragePath());
        String fileUrl = (resolvedUrl != null && !resolvedUrl.isBlank()) ? resolvedUrl : attachment.getUrl();

        return ImageAttachmentResponse.builder()
                .id(idStr)
                .attachmentId(idStr)
                .fileUrl(fileUrl)
                .mediaType(attachment.getMediaType())
                .category(attachment.getPurposeCategory())
                .description(attachment.getFileDescription())
                .sizeBytes(attachment.getSizeBytes())
                .mimeType(resolveMimeType(attachment))
                .createdAt(attachment.getCreatedAt())
                .build();
    }

    private String resolveMimeType(Attachment entity) {
        String format = entity.getFileFormat();
        if (format == null || format.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        String normalized = format.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("/")) {
            return normalized;
        }
        return switch (normalized) {
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG_VALUE;
            case "png" -> MediaType.IMAGE_PNG_VALUE;
            case "webp" -> "image/webp";
            case "heic" -> "image/heic";
            case "heif" -> "image/heif";
            case "gif" -> MediaType.IMAGE_GIF_VALUE;
            case "pdf" -> MediaType.APPLICATION_PDF_VALUE;
            default -> MediaType.APPLICATION_OCTET_STREAM_VALUE;
        };
    }

    private Map<Long, UserAccount> resolveSingleDoctorAccountMap(Long assignedDoctorPersonId) {
        if (assignedDoctorPersonId == null) {
            return Map.of();
        }
        return userAccountRepository.findByPerson_PersonId(assignedDoctorPersonId)
                .map(acc -> Map.of(assignedDoctorPersonId, acc))
                .orElse(Map.of());
    }

    private SlideMedicalRecordSummaryResponse toSlideSummaryResponse(
            MedicalRecord record,
            FormTemplate formTemplate,
            Map<Long, UserAccount> doctorAccountsByPersonId) {
        String effectiveTemplateId = resolveEffectiveTemplateId(record);
        String templateName = resolveTemplateName(record, formTemplate);
        String patientName = resolvePatientName(record);

        Long doctorPersonId = record.getAssignedDoctorId();
        String assignedDoctorId = null;
        String assignedDoctorName = null;
        if (doctorPersonId != null) {
            UserAccount doctorAccount = doctorAccountsByPersonId.get(doctorPersonId);
            assignedDoctorId = doctorAccount != null
                    ? String.valueOf(doctorAccount.getAccountId())
                    : String.valueOf(doctorPersonId);
            assignedDoctorName = resolveDoctorName(record, doctorAccount, doctorPersonId);
        }

        OffsetDateTime effectiveCreatedAt = record.getCreatedAt() != null
                ? record.getCreatedAt()
                : (record.getFirstVisitAt() != null ? record.getFirstVisitAt() : OffsetDateTime.now());

        return SlideMedicalRecordSummaryResponse.builder()
                .id(String.valueOf(record.getMedicalRecordId()))
                .patientId(String.valueOf(record.getPatientId()))
                .patientName(patientName)
                .templateId(effectiveTemplateId)
                .templateName(templateName)
                .assignedDoctorId(assignedDoctorId)
                .assignedDoctorName(assignedDoctorName)
                .status(record.getStatus())
                .instructions(record.getInstructions())
                .createdAt(effectiveCreatedAt)
                .updatedAt(record.getUpdatedAt())
                .completedAt(record.getCompletedAt())
                .build();
    }

    private String resolveEffectiveTemplateId(MedicalRecord record) {
        if (!isBlank(record.getTemplateId())) {
            return record.getTemplateId();
        }
        return "CAP".equalsIgnoreCase(record.getMedicalRecordType())
                ? DEFAULT_ACUTE_TEMPLATE_ID
                : DEFAULT_CHRONIC_TEMPLATE_ID;
    }

    private String resolveTemplateName(MedicalRecord record, FormTemplate formTemplate) {
        if (formTemplate != null && !isBlank(formTemplate.getName())) {
            return formTemplate.getName();
        }
        if (record.getFormTemplate() != null && !isBlank(record.getFormTemplate().getName())) {
            return record.getFormTemplate().getName();
        }
        return "CAP".equalsIgnoreCase(record.getMedicalRecordType())
                ? "Phiếu khám Mề đay cấp tính"
                : "Phiếu khám Mề đay mãn tính";
    }

    private String resolvePatientName(MedicalRecord record) {
        if (record.getPatient() != null && record.getPatient().getPerson() != null) {
            return record.getPatient().getPerson().getFullName();
        }
        if (record.getPatientId() == null) {
            return null;
        }
        return patientRepo.findById(record.getPatientId())
                .map(Patient::getPerson)
                .map(Person::getFullName)
                .orElse(null);
    }

    private String resolveDoctorName(MedicalRecord record, UserAccount doctorAccount, Long doctorPersonId) {
        if (doctorAccount != null && doctorAccount.getPerson() != null
                && !isBlank(doctorAccount.getPerson().getFullName())) {
            return doctorAccount.getPerson().getFullName();
        }
        if (record.getAssignedDoctor() != null && record.getAssignedDoctor().getPerson() != null) {
            return record.getAssignedDoctor().getPerson().getFullName();
        }
        return employeeRepository.findById(doctorPersonId)
                .map(Employee::getPerson)
                .map(Person::getFullName)
                .orElse(null);
    }

    private Long resolveAssignedDoctorQueryFilter(String rawAssignedDoctorId) {
        String trimmed = trimToNull(rawAssignedDoctorId);
        if (trimmed == null) {
            return null;
        }
        Long parsed = tryParsePositiveLong(trimmed);
        if (parsed == null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "assigned_doctor_id không hợp lệ: " + rawAssignedDoctorId);
        }
        return userAccountRepository.findById(parsed)
                .map(UserAccount::getPerson)
                .map(Person::getPersonId)
                .orElse(parsed);
    }

    private Long resolvePatientQueryId(Long parsedId) {
        if (patientRepo.existsById(parsedId)) {
            return parsedId;
        }
        return userAccountRepository.findById(parsedId)
                .map(UserAccount::getPerson)
                .map(Person::getPersonId)
                .orElse(parsedId);
    }

    private void checkSlideReadAccess(MedicalRecord record) {
        if (isPatientCaller() && !record.getPatientId().equals(SecurityUtils.getCurrentPersonId())) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền truy cập hồ sơ bệnh án của người khác");
        }
    }

    private void checkSlideWriteAuthorization(MedicalRecord record, boolean isPatient) {
        Long currentPersonId = SecurityUtils.getCurrentPersonId();
        if (isPatient) {
            if (!record.getPatientId().equals(currentPersonId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền cập nhật hồ sơ bệnh án của người khác");
            }
            return;
        }
        if (record.getAssignedDoctorId() == null || !record.getAssignedDoctorId().equals(currentPersonId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Chỉ bác sĩ phụ trách hồ sơ mới có quyền cập nhật phiếu khám");
        }
    }

    private boolean isPatientCaller() {
        return (SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN"))
                && !SecurityUtils.hasRole("DOCTOR")
                && !SecurityUtils.hasRole("BAC_SI")
                && !SecurityUtils.hasRole("ADMIN")
                && !SecurityUtils.hasRole("QUAN_TRI");
    }

    private void validateSlidePagination(int page, int limit) {
        if (page < 1 || limit < 1 || limit > MAX_PAGE_LIMIT) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Tham số phân trang page phải >= 1 và limit phải từ 1 đến 100");
        }
    }

    private String validateOptionalSlideStatus(String status) {
        String normalized = trimToNull(status);
        if (normalized != null && !VALID_STATUSES.contains(normalized)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Trạng thái hồ sơ không hợp lệ");
        }
        return normalized;
    }

    private Long parseSlideRecordId(String idStr) {
        Long parsed = tryParsePositiveLong(idStr);
        if (parsed == null) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy hồ sơ bệnh án: " + idStr);
        }
        return parsed;
    }

    private Long tryParsePositiveLong(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        try {
            long parsed = Long.parseLong(trimmed);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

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
