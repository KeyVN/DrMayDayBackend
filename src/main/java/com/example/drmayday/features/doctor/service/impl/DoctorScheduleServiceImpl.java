package com.example.drmayday.features.doctor.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.features.doctor.dto.DoctorScheduleItemResponse;
import com.example.drmayday.features.doctor.dto.DoctorScheduleResponse;
import com.example.drmayday.features.doctor.service.DoctorScheduleService;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class DoctorScheduleServiceImpl implements DoctorScheduleService {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> VALID_FILTERS = Set.of("today", "week", "follow_up", "all");

    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicalVisitRepository medicalVisitRepository;
    private final Clock clock;

    public DoctorScheduleServiceImpl(
            MedicalRecordRepository medicalRecordRepository,
            MedicalVisitRepository medicalVisitRepository) {
        this(medicalRecordRepository, medicalVisitRepository, Clock.system(CLINIC_ZONE));
    }

    @Autowired
    public DoctorScheduleServiceImpl(
            MedicalRecordRepository medicalRecordRepository,
            MedicalVisitRepository medicalVisitRepository,
            Clock clock) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.medicalVisitRepository = medicalVisitRepository;
        this.clock = clock != null ? clock : Clock.system(CLINIC_ZONE);
    }

    @Override
    @Transactional(readOnly = true)
    public DoctorScheduleResponse getSchedule(String filter, String dateStr) {
        String normalizedFilter = normalizeFilter(filter);
        LocalDate refDate = resolveReferenceDate(dateStr);

        boolean includeAll = SecurityUtils.hasRole("ADMIN") || SecurityUtils.hasRole("QUAN_TRI");
        Long doctorId = includeAll
                ? SecurityUtils.getCurrentUser().getPersonId()
                : SecurityUtils.getCurrentPersonId();

        List<MedicalRecord> records = medicalRecordRepository.findActiveForDoctorSchedule(doctorId, includeAll);
        if (records.isEmpty()) {
            return new DoctorScheduleResponse(refDate, normalizedFilter, 0, List.of());
        }

        List<Long> recordIds = records.stream()
                .map(MedicalRecord::getMedicalRecordId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, MedicalVisit> latestVisitByRecordId = new HashMap<>();
        if (!recordIds.isEmpty()) {
            List<MedicalVisit> visits = medicalVisitRepository
                    .findByMedicalRecordIdInOrderByVisitNumberDescMedicalVisitIdDesc(recordIds);
            for (MedicalVisit visit : visits) {
                Long recordId = visit.getMedicalRecordId();
                if (recordId == null) {
                    continue;
                }
                MedicalVisit existing = latestVisitByRecordId.get(recordId);
                if (existing == null || isNewerVisit(visit, existing)) {
                    latestVisitByRecordId.put(recordId, visit);
                }
            }
        }

        List<DoctorScheduleItemResponse> items = records.stream()
                .map(record -> toScheduleEntry(record, latestVisitByRecordId.get(record.getMedicalRecordId()), refDate))
                .filter(entry -> matchesFilter(entry.item(), normalizedFilter, refDate))
                .sorted(Comparator
                        .comparing((ScheduleEntry entry) -> entry.item().scheduledDate())
                        .thenComparing(ScheduleEntry::recordId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(ScheduleEntry::item)
                .toList();

        return new DoctorScheduleResponse(refDate, normalizedFilter, items.size(), items);
    }

    private String normalizeFilter(String filter) {
        if (filter == null || filter.isBlank()) {
            return "all";
        }
        String normalized = filter.trim().toLowerCase(Locale.ROOT);
        if (!VALID_FILTERS.contains(normalized)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Bộ lọc lịch khám không hợp lệ (chỉ chấp nhận: today, week, follow_up, all)");
        }
        return normalized;
    }

    private LocalDate resolveReferenceDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDate.now(clock.withZone(CLINIC_ZONE));
        }
        try {
            return LocalDate.parse(dateStr.trim());
        } catch (DateTimeParseException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Ngày tham chiếu phải theo định dạng YYYY-MM-DD");
        }
    }

    private boolean isNewerVisit(MedicalVisit candidate, MedicalVisit current) {
        int candVisitNo = candidate.getVisitNumber() != null ? candidate.getVisitNumber() : 0;
        int currVisitNo = current.getVisitNumber() != null ? current.getVisitNumber() : 0;
        if (candVisitNo != currVisitNo) {
            return candVisitNo > currVisitNo;
        }
        long candId = candidate.getMedicalVisitId() != null ? candidate.getMedicalVisitId() : 0L;
        long currId = current.getMedicalVisitId() != null ? current.getMedicalVisitId() : 0L;
        return candId > currId;
    }

    private ScheduleEntry toScheduleEntry(MedicalRecord record, MedicalVisit latestExam, LocalDate refDate) {
        Long recordId = record.getMedicalRecordId();
        Long latestExamId = latestExam != null ? latestExam.getMedicalVisitId() : null;
        LocalDate followUpDate = latestExam != null ? latestExam.getFollowUpDate() : null;

        LocalDate scheduledDate;
        if (followUpDate != null) {
            scheduledDate = followUpDate;
        } else if (latestExam != null && latestExam.getVisitDate() != null) {
            scheduledDate = latestExam.getVisitDate();
        } else if (record.getCreatedAt() != null) {
            scheduledDate = record.getCreatedAt().atZoneSameInstant(CLINIC_ZONE).toLocalDate();
        } else {
            scheduledDate = refDate;
        }

        int visitNumber = latestExam != null && latestExam.getVisitNumber() != null
                ? latestExam.getVisitNumber()
                : 1;
        String visitType = (followUpDate != null || visitNumber > 1) ? "follow_up" : "first_visit";

        String patientName = (record.getPatient() != null
                && record.getPatient().getPerson() != null
                && record.getPatient().getPerson().getFullName() != null
                && !record.getPatient().getPerson().getFullName().isBlank())
                ? record.getPatient().getPerson().getFullName()
                : "Bệnh nhân #" + record.getPatientId();

        String diagnosisSummary = (latestExam != null
                && latestExam.getVisitSummary() != null
                && !latestExam.getVisitSummary().isBlank())
                ? latestExam.getVisitSummary()
                : (record.getFormTemplate() != null ? record.getFormTemplate().getName() : null);

        DoctorScheduleItemResponse item = new DoctorScheduleItemResponse(
                "schedule-" + recordId + "-" + (latestExamId != null ? latestExamId : "initial"),
                String.valueOf(recordId),
                latestExamId != null ? String.valueOf(latestExamId) : null,
                record.getPatientId() != null ? String.valueOf(record.getPatientId()) : null,
                patientName,
                visitType,
                visitNumber,
                scheduledDate,
                null,
                record.getStatus(),
                diagnosisSummary,
                record.getMedicalRecordType());

        return new ScheduleEntry(recordId, item);
    }

    private boolean matchesFilter(DoctorScheduleItemResponse item, String filter, LocalDate refDate) {
        return switch (filter) {
            case "today" -> item.scheduledDate().equals(refDate);
            case "week" -> !item.scheduledDate().isBefore(refDate)
                    && !item.scheduledDate().isAfter(refDate.plusDays(7));
            case "follow_up" -> "follow_up".equals(item.visitType());
            case "all" -> true;
            default -> false;
        };
    }

    private record ScheduleEntry(Long recordId, DoctorScheduleItemResponse item) {
    }
}
