package com.example.drmayday.features.medicalrecord.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.*;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.ExamService;
import com.example.drmayday.features.medicalrecord.service.ExamFindingsService;
import com.example.drmayday.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
public class ExamServiceImpl implements ExamService {
    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> TERMINAL_RECORD_STATUSES = Set.of("completed", "cancelled");

    private final MedicalVisitRepository visitRepository;
    private final MedicalRecordRepository recordRepository;
    private final EmployeeRepository employeeRepository;
    private final ClinicRoomRepository clinicRoomRepository;
    private final ExamFindingsService examFindingsService;
    private final AcuteVisitRepository acuteVisitRepository;
    private final ChronicVisitRepository chronicVisitRepository;
    private final Clock clock;

    public ExamServiceImpl(MedicalVisitRepository visitRepository,
                           MedicalRecordRepository recordRepository,
                           EmployeeRepository employeeRepository,
                           ClinicRoomRepository clinicRoomRepository,
                           ExamFindingsService examFindingsService,
                           AcuteVisitRepository acuteVisitRepository,
                           ChronicVisitRepository chronicVisitRepository) {
        this(visitRepository, recordRepository, employeeRepository, clinicRoomRepository,
                examFindingsService, acuteVisitRepository, chronicVisitRepository, Clock.system(CLINIC_ZONE));
    }

    @Autowired
    public ExamServiceImpl(MedicalVisitRepository visitRepository,
                           MedicalRecordRepository recordRepository,
                           EmployeeRepository employeeRepository,
                           ClinicRoomRepository clinicRoomRepository,
                           ExamFindingsService examFindingsService,
                           AcuteVisitRepository acuteVisitRepository,
                           ChronicVisitRepository chronicVisitRepository,
                           Clock clock) {
        this.visitRepository = visitRepository;
        this.recordRepository = recordRepository;
        this.employeeRepository = employeeRepository;
        this.clinicRoomRepository = clinicRoomRepository;
        this.examFindingsService = examFindingsService;
        this.acuteVisitRepository = acuteVisitRepository;
        this.chronicVisitRepository = chronicVisitRepository;
        this.clock = clock != null ? clock : Clock.system(CLINIC_ZONE);
    }

    /** MEDICAL_RECORDS_CREATE_EXAM - Creates an exam under a medical record and initializes the matching empty CAP or MAN exam subtype. */
    @Override
    @Transactional
    public ExamResponse createExam(CreateExamRequest request) {
        MedicalRecord record = recordRepository.findByIdForUpdate(request.getRecordId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        if (record.getStatus() != null && TERMINAL_RECORD_STATUSES.contains(record.getStatus().toLowerCase(Locale.ROOT))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã hoàn tất hoặc đã hủy, không thể tạo phiên khám");
        }
        Long doctorId = SecurityUtils.getCurrentPersonId();
        if (!SecurityUtils.hasRole("ADMIN") && !SecurityUtils.hasRole("QUAN_TRI")
                && record.getAssignedDoctorId() != null
                && !Objects.equals(record.getAssignedDoctorId(), doctorId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Chỉ bác sĩ phụ trách hồ sơ mới có quyền tạo phiên khám");
        }
        if (!employeeRepository.existsById(doctorId)) {
            throw new AppException(ErrorCode.EMPLOYEE_PROFILE_NOT_FOUND);
        }
        validateClinic(request.getClinicId());

        LocalDate examDate = request.getExamDate() != null ? request.getExamDate() : todayInClinicZone();
        Integer visitNumber = request.getVisitNumber() != null
                ? request.getVisitNumber()
                : visitRepository.findMaxVisitNumberByMedicalRecordId(record.getMedicalRecordId()) + 1;
        validateExamFields(examDate, request.getFollowUpDate(), request.getHasFever(),
                request.getFeverTemperatureC());
        if (visitNumber < 1) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "visit_number must be at least 1");
        }
        if (visitRepository.existsByMedicalRecordIdAndVisitNumber(record.getMedicalRecordId(), visitNumber)) {
            throw new AppException(ErrorCode.DUPLICATE_EXAM_SEQUENCE);
        }

        MedicalVisit visit = MedicalVisit.builder()
                .medicalRecordId(record.getMedicalRecordId())
                .physicianId(doctorId)
                .clinicRoomId(request.getClinicId())
                .medicalRecordType(record.getMedicalRecordType())
                .visitDate(examDate)
                .visitNumber(visitNumber)
                .visitType(request.getExamSessionType())
                .serumSampleStored(request.getSerumSampleCollected())
                .fever(request.getHasFever())
                .feverTemperatureCelsius(request.getFeverTemperatureC())
                .followUpDate(request.getFollowUpDate())
                .visitSummary(request.getVisitSummary())
                .nextVisitManagement(request.getNextVisitPlan())
                .instructions(request.getInstructions())
                .build();
        visit = visitRepository.saveAndFlush(visit);
        ensureVisitSubtype(visit);

        return ExamResponse.from(visit);
    }

    /** MEDICAL_RECORDS_GET_LIST_EXAMS - Returns all exam summaries for a medical record, ordered by visit number or exam date. */
    @Override
    @Transactional(readOnly = true)
    public List<ExamSummaryResponse> getListExams(Long recordId) {
        MedicalRecord record = recordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        checkPatientAccess(record);
        return visitRepository.findByMedicalRecordIdOrderByVisitNumberAsc(recordId).stream()
                .map(this::mapSummary)
                .toList();
    }

    /** MEDICAL_RECORDS_GET_LIST_EXAMS - Returns a page of exam summaries for a medical record, ordered by visit number or exam date. */
    @Override
    @Transactional(readOnly = true)
    public Page<ExamSummaryResponse> getListExams(Long recordId, int page, int pageSize) {
        MedicalRecord record = recordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        checkPatientAccess(record);
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "page must be at least 1 and page_size must be between 1 and 100");
        }
        return visitRepository.findByMedicalRecordIdOrderByVisitNumberAsc(recordId, PageRequest.of(page - 1, pageSize))
                .map(this::mapSummary);
    }

    /** MEDICAL_RECORDS_GET_EXAM_DETAILS - Returns general exam information together with the CAP or MAN subtype data for the requested exam. */
    @Override
    @Transactional(readOnly = true)
    public ExamDetailResponse getExamDetails(Long examId) {
        MedicalVisit visit = requireVisit(examId);
        MedicalRecord record = recordRepository.findById(visit.getMedicalRecordId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        checkPatientAccess(record);
        Object findings = "CAP".equals(visit.getMedicalRecordType())
                ? examFindingsService.getAcuteExamFindings(examId)
                : examFindingsService.getChronicExamFindings(examId);
        ExamResponse summary = mapResponse(visit);
        return ExamDetailResponse.builder()
                .examId(summary.getExamId())
                .recordId(summary.getRecordId())
                .recordType(summary.getRecordType())
                .doctor(summary.getDoctor())
                .clinic(summary.getClinic())
                .visitNumber(summary.getVisitNumber())
                .examDate(summary.getExamDate())
                .examSessionType(summary.getExamSessionType())
                .serumSampleCollected(summary.getSerumSampleCollected())
                .hasFever(summary.getHasFever())
                .feverTemperatureC(summary.getFeverTemperatureC())
                .followUpDate(summary.getFollowUpDate())
                .visitSummary(summary.getVisitSummary())
                .nextVisitPlan(summary.getNextVisitPlan())
                .instructions(summary.getInstructions())
                .clinicalFindings(findings)
                .build();
    }

    /** MEDICAL_RECORDS_UPDATE_EXAM - Updates general exam fields such as fever, temperature, serum collection, follow-up date, visit summary, next-visit plan, and instructions. */
    @Override
    @Transactional
    public ExamResponse updateExam(Long examId, UpdateExamRequest request) {
        MedicalVisit visit = requireVisit(examId);
        validateClinic(request.getClinicId());
        LocalDate examDate = request.getExamDate() != null ? request.getExamDate() : visit.getVisitDate();
        LocalDate followUpDate = request.getFollowUpDate() != null ? request.getFollowUpDate() : visit.getFollowUpDate();
        Boolean fever = request.getHasFever() != null ? request.getHasFever() : visit.getFever();
        BigDecimal feverTemperature = request.getFeverTemperatureC() != null
                ? request.getFeverTemperatureC() : visit.getFeverTemperatureCelsius();
        validateExamFields(examDate, followUpDate, fever, feverTemperature);

        if (request.getClinicId() != null) visit.setClinicRoomId(request.getClinicId());
        if (request.getExamDate() != null) visit.setVisitDate(examDate);
        if (request.getExamSessionType() != null) visit.setVisitType(request.getExamSessionType());
        if (request.getSerumSampleCollected() != null) visit.setSerumSampleStored(request.getSerumSampleCollected());
        if (request.getHasFever() != null) visit.setFever(request.getHasFever());
        if (request.getFeverTemperatureC() != null) visit.setFeverTemperatureCelsius(request.getFeverTemperatureC());
        if (request.getFollowUpDate() != null) visit.setFollowUpDate(request.getFollowUpDate());
        if (request.getVisitSummary() != null) visit.setVisitSummary(request.getVisitSummary());
        if (request.getNextVisitPlan() != null) visit.setNextVisitManagement(request.getNextVisitPlan());
        if (request.getInstructions() != null) visit.setInstructions(request.getInstructions());
        return ExamResponse.from(visitRepository.saveAndFlush(visit));
    }

    @Override
    @Transactional
    public MedicalVisit ensurePrimaryVisitBridge(Long recordId, Long doctorPersonId) {
        MedicalRecord record = recordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + recordId));

        Optional<MedicalVisit> existingVisit = visitRepository
                .findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(recordId);
        if (existingVisit.isPresent()) {
            MedicalVisit visit = existingVisit.get();
            ensureVisitSubtype(visit);
            return visit;
        }

        Long resolvedDoctorId = doctorPersonId != null ? doctorPersonId : record.getAssignedDoctorId();
        if (resolvedDoctorId == null || !employeeRepository.existsById(resolvedDoctorId)) {
            throw new AppException(ErrorCode.EMPLOYEE_PROFILE_NOT_FOUND);
        }

        MedicalVisit created = visitRepository.saveAndFlush(MedicalVisit.builder()
                .medicalRecordId(record.getMedicalRecordId())
                .physicianId(resolvedDoctorId)
                .medicalRecordType(record.getMedicalRecordType())
                .visitDate(todayInClinicZone())
                .visitNumber(1)
                .build());
        ensureVisitSubtype(created);
        return created;
    }

    private LocalDate todayInClinicZone() {
        return LocalDate.now(clock.withZone(CLINIC_ZONE));
    }

    private void ensureVisitSubtype(MedicalVisit visit) {
        if ("CAP".equalsIgnoreCase(visit.getMedicalRecordType())) {
            if (!acuteVisitRepository.existsById(visit.getMedicalVisitId())) {
                acuteVisitRepository.saveAndFlush(AcuteVisit.builder()
                        .medicalVisitId(visit.getMedicalVisitId())
                        .newEntity(true)
                        .build());
            }
        } else {
            if (!chronicVisitRepository.existsById(visit.getMedicalVisitId())) {
                chronicVisitRepository.saveAndFlush(ChronicVisit.builder()
                        .medicalVisitId(visit.getMedicalVisitId())
                        .newEntity(true)
                        .build());
            }
        }
    }

    private ExamSummaryResponse mapSummary(MedicalVisit visit) {
        ExamResponse response = mapResponse(visit);
        return ExamSummaryResponse.builder()
                .examId(response.getExamId())
                .recordId(response.getRecordId())
                .recordType(response.getRecordType())
                .doctor(response.getDoctor())
                .clinic(response.getClinic())
                .visitNumber(response.getVisitNumber())
                .examDate(response.getExamDate())
                .examSessionType(response.getExamSessionType())
                .serumSampleCollected(response.getSerumSampleCollected())
                .hasFever(response.getHasFever())
                .feverTemperatureC(response.getFeverTemperatureC())
                .followUpDate(response.getFollowUpDate())
                .visitSummary(response.getVisitSummary())
                .build();
    }

    private ExamResponse mapResponse(MedicalVisit visit) {
        Employee employee = employeeRepository.findById(visit.getPhysicianId()).orElse(null);
        String doctorName = employee != null && employee.getPerson() != null
                ? employee.getPerson().getFullName() : null;
        String clinicName = visit.getClinicRoomId() == null ? null
                : clinicRoomRepository.findById(visit.getClinicRoomId()).map(room -> room.getName()).orElse(null);
        return ExamResponse.summary(visit, doctorName, clinicName);
    }

    private MedicalVisit requireVisit(Long examId) {
        return visitRepository.findById(examId)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND));
    }

    private void validateClinic(Long clinicId) {
        if (clinicId != null && !clinicRoomRepository.existsById(clinicId)) {
            throw new AppException(ErrorCode.CLINIC_NOT_FOUND);
        }
    }

    private void validateExamFields(LocalDate examDate, LocalDate followUpDate, Boolean hasFever,
                                    BigDecimal temperature) {
        if (followUpDate != null && followUpDate.isBefore(examDate)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "follow_up_date must not precede exam_date");
        }
        if (temperature != null && temperature.signum() <= 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "fever_temperature_c must be positive");
        }
        if (Boolean.TRUE.equals(hasFever) && temperature == null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "fever_temperature_c is required when has_fever is true");
        }
    }

    private void checkPatientAccess(MedicalRecord record) {
        if ((SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN"))
                && !record.getPatientId().equals(SecurityUtils.getCurrentPersonId())) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }
    }
}
