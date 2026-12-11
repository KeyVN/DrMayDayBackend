package com.example.drmayday.features.medicalrecord.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.AcuteVisit;
import com.example.drmayday.entity.ChronicVisit;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.features.medicalrecord.dto.AcuteExamFindingsResponse;
import com.example.drmayday.features.medicalrecord.dto.ChronicExamFindingsResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertAcuteExamFindingsRequest;
import com.example.drmayday.features.medicalrecord.dto.UpsertChronicExamFindingsRequest;
import com.example.drmayday.features.medicalrecord.service.ExamFindingsService;
import com.example.drmayday.repository.AcuteVisitRepository;
import com.example.drmayday.repository.ChronicVisitRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
public class ExamFindingsServiceImpl implements ExamFindingsService {

    private static final Set<String> TERMINAL_RECORD_STATUSES = Set.of("completed", "cancelled");

    private final MedicalVisitRepository medicalVisitRepository;
    private final AcuteVisitRepository acuteVisitRepository;
    private final ChronicVisitRepository chronicVisitRepository;
    private final @Nullable MedicalRecordRepository medicalRecordRepository;

    public ExamFindingsServiceImpl(MedicalVisitRepository medicalVisitRepository,
                                  AcuteVisitRepository acuteVisitRepository,
                                  ChronicVisitRepository chronicVisitRepository) {
        this(medicalVisitRepository, acuteVisitRepository, chronicVisitRepository, null);
    }

    @Autowired
    public ExamFindingsServiceImpl(MedicalVisitRepository medicalVisitRepository,
                                   AcuteVisitRepository acuteVisitRepository,
                                   ChronicVisitRepository chronicVisitRepository,
                                   @Nullable MedicalRecordRepository medicalRecordRepository) {
        this.medicalVisitRepository = medicalVisitRepository;
        this.acuteVisitRepository = acuteVisitRepository;
        this.chronicVisitRepository = chronicVisitRepository;
        this.medicalRecordRepository = medicalRecordRepository;
    }

    /** MEDICAL_RECORDS_GET_EXAM_DETAILS - Retrieves CAP-specific clinical findings associated with the requested exam. */
    @Override
    @Transactional(readOnly = true)
    public AcuteExamFindingsResponse getAcuteExamFindings(Long examId) {
        return acuteVisitRepository.findById(examId)
                .map(visit -> AcuteExamFindingsResponse.builder()
                        .examId(examId)
                        .loaiBenhAn("CAP")
                        .coSanPhu(visit.getHasWheals())
                        .coAnhSanPhu(visit.getHasWhealPhotos())
                        .trieuChungDaGhiRo(visit.getSkinSymptoms())
                        .trieuChungHoHapGhiRo(visit.getRespiratorySymptoms())
                        .respiratorySymptomsVsUsual(visit.getRespiratorySymptomsComparedToUsual())
                        .trieuChungTuanHoanGhiRo(visit.getCardiovascularSymptoms())
                        .cardiovascularSymptomsVsUsual(visit.getCardiovascularSymptomsComparedToUsual())
                        .trieuChungTieuHoaGhiRo(visit.getGastrointestinalSymptoms())
                        .gastrointestinalSymptomsVsUsual(visit.getGastrointestinalSymptomsComparedToUsual())
                        .soLanNon(visit.getVomitingEpisodes())
                        .build())
                .orElse(null);
    }

    /** MEDICAL_RECORDS_GET_EXAM_DETAILS - Retrieves MAN-specific clinical findings associated with the requested exam. */
    @Override
    @Transactional(readOnly = true)
    public ChronicExamFindingsResponse getChronicExamFindings(Long examId) {
        return chronicVisitRepository.findById(examId)
                .map(visit -> ChronicExamFindingsResponse.builder()
                        .examId(examId)
                        .loaiBenhAn("MAN")
                        .hienTaiCoSanPhu(visit.getCurrentlyHasWheals())
                        .uuTheNgauNhien(visit.getSpontaneousPredominance())
                        .trongDotCoPhuMach(visit.getAngioedemaDuringEpisode())
                        .hienTaiCoPhuMach(visit.getCurrentlyHasAngioedema())
                        .phuViTriMat(visit.getEyelidEdema())
                        .phuViTriMoi(visit.getLipEdema())
                        .phuViTriLuoi(visit.getTongueEdema())
                        .phuViTriThanhQuan(visit.getLaryngealEdema())
                        .phuViTriBoPhanSinhDuc(visit.getGenitalEdema())
                        .phuViTriKhac(visit.getEdemaAtOtherLocation())
                        .phuViTriKhacGhiRo(visit.getOtherEdemaLocationDescription())
                        .thoiGianTonTaiPhuMach(visit.getAngioedemaDurationWithoutMedication())
                        .diemAas7(visit.getAas7Score() != null ? visit.getAas7Score().intValue() : null)
                        .chanDoanTaiKham(visit.getFollowUpDiagnosis())
                        .whealLocations(visit.getWhealLocations())
                        .whealExacerbatingFactors(visit.getPapularUrticariaAggravatingFactor())
                        .whealOccurrenceContext(visit.getWhealOnsetContext())
                        .angioedemaEpisodeCount(visit.getAngioedemaEpisodesInCurrentPeriod())
                        .angioedemaOccurrenceContext(visit.getAngioedemaOnsetContext())
                        .severeAngioedemaHospitalizationCount(visit.getAngioedemaHospitalizations())
                        .angioedemaDurationWithMedication(visit.getAngioedemaDurationWithMedication())
                        .angioedemaSide(visit.getAngioedemaSide())
                        .spontaneousUrticariaDurationWeeks(visit.getSpontaneousDurationWeeks())
                        .inducibleUrticariaPredominant(visit.getInduciblePredominance())
                        .inducibleUrticariaDurationWeeks(visit.getInducibleDurationWeeks())
                        .equivalentUrticariaPattern(visit.getEquivalentPredominance())
                        .urticariaPatternUnknown(visit.getPredominanceUnknown())
                        .onsetOrderRelativeToWheals(visit.getOnsetOrderComparedToWheals())
                        .angioedemaWithinLastWeek(visit.getAngioedemaWithinLastWeek())
                        .occurrenceInterval(visit.getOnsetInterval())
                        .otherFacialSwelling(visit.getOtherFacialEdema())
                        .footSwelling(visit.getFootEdema())
                        .handSwelling(visit.getHandEdema())
                        .otherOrganAbnormalities(visit.getOtherOrganAbnormality())
                        .otherOrganAbnormalityDetails(visit.getOtherOrganAbnormalityDescription())
                        .build())
                .orElse(null);
    }

    /** MEDICAL_RECORDS_UPSERT_ACUTE_EXAM_FINDINGS - Creates or updates CAP exam findings covering skin and mucosal, respiratory, circulatory, and digestive symptoms, wheals, and vomiting frequency. */
    @Override
    @Transactional
    public AcuteExamFindingsResponse upsertAcuteExamFindings(UpsertAcuteExamFindingsRequest req) {
        if (req == null || req.getExamId() == null || req.getExamId().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: exam_id");
        }

        Long examIdLong;
        try {
            examIdLong = Long.parseLong(req.getExamId().trim());
        } catch (NumberFormatException e) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tham số exam_id phải là giá trị số");
        }

        MedicalVisit visit = medicalVisitRepository.findById(examIdLong)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND, "Không tìm thấy phiên khám: " + examIdLong));

        if (!"CAP".equalsIgnoreCase(visit.getMedicalRecordType())) {
            throw new AppException(ErrorCode.RECORD_TYPE_MISMATCH, "Phiên khám không phải là phiên khám cấp tính");
        }
        assertVisitRecordMutableAndAuthorized(visit);

        if (req.getSoLanNon() != null && req.getSoLanNon() < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Số lần nôn phải là giá trị không âm");
        }

        AcuteVisit acuteVisit = acuteVisitRepository.findById(examIdLong).orElse(null);
        if (acuteVisit == null) {
            acuteVisit = AcuteVisit.builder()
                    .medicalVisitId(examIdLong)
                    .newEntity(true)
                    .build();
        }

        if (req.getCoSanPhu() != null) {
            acuteVisit.setHasWheals(req.getCoSanPhu());
        }
        if (req.getCoAnhSanPhu() != null) {
            acuteVisit.setHasWhealPhotos(req.getCoAnhSanPhu());
        }
        if (req.getSoLanNon() != null) {
            acuteVisit.setVomitingEpisodes(req.getSoLanNon());
        }
        if (req.getTrieuChungDaGhiRo() != null) {
            acuteVisit.setSkinSymptoms(req.getTrieuChungDaGhiRo());
        } else if (Boolean.TRUE.equals(req.getTrieuChungDaNiemMac())) {
            acuteVisit.setSkinSymptoms("Có triệu chứng da niêm mạc");
        }
        if (req.getTrieuChungHoHapGhiRo() != null) {
            acuteVisit.setRespiratorySymptoms(req.getTrieuChungHoHapGhiRo());
        } else if (Boolean.TRUE.equals(req.getTrieuChungHoHap())) {
            acuteVisit.setRespiratorySymptoms("Có triệu chứng hô hấp");
        }
        if (req.getTrieuChungTuanHoanGhiRo() != null) {
            acuteVisit.setCardiovascularSymptoms(req.getTrieuChungTuanHoanGhiRo());
        } else if (Boolean.TRUE.equals(req.getTrieuChungTuanHoan())) {
            acuteVisit.setCardiovascularSymptoms("Có triệu chứng tuần hoàn");
        }
        if (req.getTrieuChungTieuHoaGhiRo() != null) {
            acuteVisit.setGastrointestinalSymptoms(req.getTrieuChungTieuHoaGhiRo());
        } else if (Boolean.TRUE.equals(req.getTrieuChungTieuHoa())) {
            acuteVisit.setGastrointestinalSymptoms("Có triệu chứng tiêu hóa");
        }
        if (req.getRespiratorySymptomsVsUsual() != null) {
            acuteVisit.setRespiratorySymptomsComparedToUsual(req.getRespiratorySymptomsVsUsual());
        }
        if (req.getCardiovascularSymptomsVsUsual() != null) {
            acuteVisit.setCardiovascularSymptomsComparedToUsual(req.getCardiovascularSymptomsVsUsual());
        }
        if (req.getGastrointestinalSymptomsVsUsual() != null) {
            acuteVisit.setGastrointestinalSymptomsComparedToUsual(req.getGastrointestinalSymptomsVsUsual());
        }

        acuteVisitRepository.save(acuteVisit);

        return AcuteExamFindingsResponse.builder()
                .examId(examIdLong)
                .loaiBenhAn("CAP")
                .coSanPhu(req.getCoSanPhu() != null ? req.getCoSanPhu() : acuteVisit.getHasWheals())
                .coAnhSanPhu(req.getCoAnhSanPhu() != null ? req.getCoAnhSanPhu() : acuteVisit.getHasWhealPhotos())
                .trieuChungDaNiemMac(req.getTrieuChungDaNiemMac())
                .trieuChungDaGhiRo(req.getTrieuChungDaGhiRo() != null ? req.getTrieuChungDaGhiRo() : acuteVisit.getSkinSymptoms())
                .trieuChungHoHap(req.getTrieuChungHoHap())
                .trieuChungHoHapGhiRo(req.getTrieuChungHoHapGhiRo() != null ? req.getTrieuChungHoHapGhiRo() : acuteVisit.getRespiratorySymptoms())
                .trieuChungTuanHoan(req.getTrieuChungTuanHoan())
                .trieuChungTuanHoanGhiRo(req.getTrieuChungTuanHoanGhiRo() != null ? req.getTrieuChungTuanHoanGhiRo() : acuteVisit.getCardiovascularSymptoms())
                .trieuChungTieuHoa(req.getTrieuChungTieuHoa())
                .trieuChungTieuHoaGhiRo(req.getTrieuChungTieuHoaGhiRo() != null ? req.getTrieuChungTieuHoaGhiRo() : acuteVisit.getGastrointestinalSymptoms())
                .soLanNon(req.getSoLanNon() != null ? req.getSoLanNon() : acuteVisit.getVomitingEpisodes())
                .respiratorySymptomsVsUsual(acuteVisit.getRespiratorySymptomsComparedToUsual())
                .cardiovascularSymptomsVsUsual(acuteVisit.getCardiovascularSymptomsComparedToUsual())
                .gastrointestinalSymptomsVsUsual(acuteVisit.getGastrointestinalSymptomsComparedToUsual())
                .build();
    }

    /** MEDICAL_RECORDS_UPSERT_CHRONIC_EXAM_FINDINGS - Creates or updates MAN exam findings covering wheal characteristics, angioedema sites, the physician-entered AAS7 score, and the follow-up diagnosis. */
    @Override
    @Transactional
    public ChronicExamFindingsResponse upsertChronicExamFindings(UpsertChronicExamFindingsRequest req) {
        if (req == null || req.getExamId() == null || req.getExamId().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: exam_id");
        }

        Long examIdLong;
        try {
            examIdLong = Long.parseLong(req.getExamId().trim());
        } catch (NumberFormatException e) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tham số exam_id phải là giá trị số");
        }

        MedicalVisit visit = medicalVisitRepository.findById(examIdLong)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND, "Không tìm thấy phiên khám: " + examIdLong));

        if (!"MAN".equalsIgnoreCase(visit.getMedicalRecordType())) {
            throw new AppException(ErrorCode.RECORD_TYPE_MISMATCH, "Phiên khám không phải là phiên khám mạn tính");
        }
        assertVisitRecordMutableAndAuthorized(visit);

        if (req.getDiemAas7() != null && (req.getDiemAas7() < 0 || req.getDiemAas7() > 105)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Điểm aas7 phải nằm trong khoảng từ 0 đến 105");
        }
        if (isNegative(req.getAngioedemaEpisodeCount()) || isNegative(req.getSevereAngioedemaHospitalizationCount())
                || isNegative(req.getSpontaneousUrticariaDurationWeeks())
                || isNegative(req.getInducibleUrticariaDurationWeeks())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Episode counts and durations must be non-negative");
        }

        if (Boolean.TRUE.equals(req.getPhuViTriKhac()) && (req.getPhuViTriKhacGhiRo() == null || req.getPhuViTriKhacGhiRo().isBlank())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mô tả vị trí phù khác là bắt buộc khi phu_vi_tri_khac=true");
        }
        if (Boolean.FALSE.equals(req.getPhuViTriKhac()) && req.getPhuViTriKhacGhiRo() != null && !req.getPhuViTriKhacGhiRo().isBlank()) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mô tả vị trí phù khác phải để trống khi phu_vi_tri_khac=false");
        }

        ChronicVisit chronicVisit = chronicVisitRepository.findById(examIdLong).orElse(null);
        if (chronicVisit == null) {
            chronicVisit = ChronicVisit.builder()
                    .medicalVisitId(examIdLong)
                    .newEntity(true)
                    .build();
        }

        if (req.getHienTaiCoSanPhu() != null) {
            chronicVisit.setCurrentlyHasWheals(req.getHienTaiCoSanPhu());
        }
        if (req.getUuTheNgauNhien() != null) {
            chronicVisit.setSpontaneousPredominance(req.getUuTheNgauNhien());
        }
        if (req.getTrongDotCoPhuMach() != null) {
            chronicVisit.setAngioedemaDuringEpisode(req.getTrongDotCoPhuMach());
        }
        if (req.getHienTaiCoPhuMach() != null) {
            chronicVisit.setCurrentlyHasAngioedema(req.getHienTaiCoPhuMach());
        }
        if (req.getPhuViTriMat() != null) {
            chronicVisit.setEyelidEdema(req.getPhuViTriMat());
        }
        if (req.getPhuViTriMoi() != null) {
            chronicVisit.setLipEdema(req.getPhuViTriMoi());
        }
        if (req.getPhuViTriLuoi() != null) {
            chronicVisit.setTongueEdema(req.getPhuViTriLuoi());
        }
        if (req.getPhuViTriThanhQuan() != null) {
            chronicVisit.setLaryngealEdema(req.getPhuViTriThanhQuan());
        }
        if (req.getPhuViTriBanTayChan() != null) {
            chronicVisit.setHandEdema(req.getPhuViTriBanTayChan());
            chronicVisit.setFootEdema(req.getPhuViTriBanTayChan());
        }
        if (req.getPhuViTriBoPhanSinhDuc() != null) {
            chronicVisit.setGenitalEdema(req.getPhuViTriBoPhanSinhDuc());
        }
        if (req.getPhuViTriKhac() != null) {
            chronicVisit.setEdemaAtOtherLocation(req.getPhuViTriKhac());
            if (Boolean.FALSE.equals(req.getPhuViTriKhac())) {
                chronicVisit.setOtherEdemaLocationDescription(null);
            }
        }
        if (req.getPhuViTriKhacGhiRo() != null) {
            chronicVisit.setOtherEdemaLocationDescription(req.getPhuViTriKhacGhiRo());
        }
        if (req.getDiemAas7() != null) {
            chronicVisit.setAas7Score(req.getDiemAas7().shortValue());
        }
        if (req.getChanDoanTaiKham() != null) {
            chronicVisit.setFollowUpDiagnosis(req.getChanDoanTaiKham());
        }
        if (req.getThoiGianTonTaiPhuMach() != null) {
            chronicVisit.setAngioedemaDurationWithoutMedication(req.getThoiGianTonTaiPhuMach());
        }
        if (req.getWhealLocations() != null) chronicVisit.setWhealLocations(req.getWhealLocations());
        if (req.getWhealExacerbatingFactors() != null) chronicVisit.setPapularUrticariaAggravatingFactor(req.getWhealExacerbatingFactors());
        if (req.getWhealOccurrenceContext() != null) chronicVisit.setWhealOnsetContext(req.getWhealOccurrenceContext());
        if (req.getAngioedemaEpisodeCount() != null) chronicVisit.setAngioedemaEpisodesInCurrentPeriod(req.getAngioedemaEpisodeCount());
        if (req.getAngioedemaOccurrenceContext() != null) chronicVisit.setAngioedemaOnsetContext(req.getAngioedemaOccurrenceContext());
        if (req.getSevereAngioedemaHospitalizationCount() != null) chronicVisit.setAngioedemaHospitalizations(req.getSevereAngioedemaHospitalizationCount());
        if (req.getAngioedemaDurationWithMedication() != null) chronicVisit.setAngioedemaDurationWithMedication(req.getAngioedemaDurationWithMedication());
        if (req.getAngioedemaSide() != null) chronicVisit.setAngioedemaSide(req.getAngioedemaSide());
        if (req.getSpontaneousUrticariaDurationWeeks() != null) chronicVisit.setSpontaneousDurationWeeks(req.getSpontaneousUrticariaDurationWeeks());
        if (req.getInducibleUrticariaPredominant() != null) chronicVisit.setInduciblePredominance(req.getInducibleUrticariaPredominant());
        if (req.getInducibleUrticariaDurationWeeks() != null) chronicVisit.setInducibleDurationWeeks(req.getInducibleUrticariaDurationWeeks());
        if (req.getEquivalentUrticariaPattern() != null) chronicVisit.setEquivalentPredominance(req.getEquivalentUrticariaPattern());
        if (req.getUrticariaPatternUnknown() != null) chronicVisit.setPredominanceUnknown(req.getUrticariaPatternUnknown());
        if (req.getOnsetOrderRelativeToWheals() != null) chronicVisit.setOnsetOrderComparedToWheals(req.getOnsetOrderRelativeToWheals());
        if (req.getAngioedemaWithinLastWeek() != null) chronicVisit.setAngioedemaWithinLastWeek(req.getAngioedemaWithinLastWeek());
        if (req.getOccurrenceInterval() != null) chronicVisit.setOnsetInterval(req.getOccurrenceInterval());
        if (req.getOtherFacialSwelling() != null) chronicVisit.setOtherFacialEdema(req.getOtherFacialSwelling());
        if (req.getFootSwelling() != null) chronicVisit.setFootEdema(req.getFootSwelling());
        if (req.getHandSwelling() != null) chronicVisit.setHandEdema(req.getHandSwelling());
        if (req.getOtherOrganAbnormalities() != null) chronicVisit.setOtherOrganAbnormality(req.getOtherOrganAbnormalities());
        if (req.getOtherOrganAbnormalityDetails() != null) chronicVisit.setOtherOrganAbnormalityDescription(req.getOtherOrganAbnormalityDetails());

        chronicVisitRepository.save(chronicVisit);

        return ChronicExamFindingsResponse.builder()
                .examId(examIdLong)
                .loaiBenhAn("MAN")
                .hienTaiCoSanPhu(req.getHienTaiCoSanPhu() != null ? req.getHienTaiCoSanPhu() : chronicVisit.getCurrentlyHasWheals())
                .coAnhSanPhu(req.getCoAnhSanPhu())
                .uuTheNgauNhien(req.getUuTheNgauNhien() != null ? req.getUuTheNgauNhien() : chronicVisit.getSpontaneousPredominance())
                .thoiGianTonTaiSanPhu(req.getThoiGianTonTaiSanPhu())
                .trongDotCoPhuMach(req.getTrongDotCoPhuMach() != null ? req.getTrongDotCoPhuMach() : chronicVisit.getAngioedemaDuringEpisode())
                .hienTaiCoPhuMach(req.getHienTaiCoPhuMach() != null ? req.getHienTaiCoPhuMach() : chronicVisit.getCurrentlyHasAngioedema())
                .coAnhPhuMach(req.getCoAnhPhuMach())
                .phuViTriMat(req.getPhuViTriMat() != null ? req.getPhuViTriMat() : chronicVisit.getEyelidEdema())
                .phuViTriMoi(req.getPhuViTriMoi() != null ? req.getPhuViTriMoi() : chronicVisit.getLipEdema())
                .phuViTriLuoi(req.getPhuViTriLuoi() != null ? req.getPhuViTriLuoi() : chronicVisit.getTongueEdema())
                .phuViTriThanhQuan(req.getPhuViTriThanhQuan() != null ? req.getPhuViTriThanhQuan() : chronicVisit.getLaryngealEdema())
                .phuViTriBanTayChan(req.getPhuViTriBanTayChan() != null
                        ? req.getPhuViTriBanTayChan()
                        : (Boolean.TRUE.equals(chronicVisit.getHandEdema()) || Boolean.TRUE.equals(chronicVisit.getFootEdema())
                                ? Boolean.TRUE
                                : chronicVisit.getHandEdema()))
                .phuViTriBoPhanSinhDuc(req.getPhuViTriBoPhanSinhDuc() != null ? req.getPhuViTriBoPhanSinhDuc() : chronicVisit.getGenitalEdema())
                .phuViTriKhac(req.getPhuViTriKhac() != null ? req.getPhuViTriKhac() : chronicVisit.getEdemaAtOtherLocation())
                .phuViTriKhacGhiRo(req.getPhuViTriKhacGhiRo() != null ? req.getPhuViTriKhacGhiRo() : chronicVisit.getOtherEdemaLocationDescription())
                .thoiGianTonTaiPhuMach(req.getThoiGianTonTaiPhuMach() != null ? req.getThoiGianTonTaiPhuMach() : chronicVisit.getAngioedemaDurationWithoutMedication())
                .diemAas7(req.getDiemAas7() != null ? req.getDiemAas7() : (chronicVisit.getAas7Score() != null ? chronicVisit.getAas7Score().intValue() : null))
                .chanDoanTaiKham(req.getChanDoanTaiKham() != null ? req.getChanDoanTaiKham() : chronicVisit.getFollowUpDiagnosis())
                .whealLocations(chronicVisit.getWhealLocations())
                .whealExacerbatingFactors(chronicVisit.getPapularUrticariaAggravatingFactor())
                .whealOccurrenceContext(chronicVisit.getWhealOnsetContext())
                .angioedemaEpisodeCount(chronicVisit.getAngioedemaEpisodesInCurrentPeriod())
                .angioedemaOccurrenceContext(chronicVisit.getAngioedemaOnsetContext())
                .severeAngioedemaHospitalizationCount(chronicVisit.getAngioedemaHospitalizations())
                .angioedemaDurationWithMedication(chronicVisit.getAngioedemaDurationWithMedication())
                .angioedemaSide(chronicVisit.getAngioedemaSide())
                .spontaneousUrticariaDurationWeeks(chronicVisit.getSpontaneousDurationWeeks())
                .inducibleUrticariaPredominant(chronicVisit.getInduciblePredominance())
                .inducibleUrticariaDurationWeeks(chronicVisit.getInducibleDurationWeeks())
                .equivalentUrticariaPattern(chronicVisit.getEquivalentPredominance())
                .urticariaPatternUnknown(chronicVisit.getPredominanceUnknown())
                .onsetOrderRelativeToWheals(chronicVisit.getOnsetOrderComparedToWheals())
                .angioedemaWithinLastWeek(chronicVisit.getAngioedemaWithinLastWeek())
                .occurrenceInterval(chronicVisit.getOnsetInterval())
                .otherFacialSwelling(chronicVisit.getOtherFacialEdema())
                .footSwelling(chronicVisit.getFootEdema())
                .handSwelling(chronicVisit.getHandEdema())
                .otherOrganAbnormalities(chronicVisit.getOtherOrganAbnormality())
                .otherOrganAbnormalityDetails(chronicVisit.getOtherOrganAbnormalityDescription())
                .build();
    }

    private void assertVisitRecordMutableAndAuthorized(MedicalVisit visit) {
        if (medicalRecordRepository == null || visit.getMedicalRecordId() == null) {
            return;
        }
        MedicalRecord record = medicalRecordRepository.findById(visit.getMedicalRecordId()).orElse(null);
        if (record == null) {
            return;
        }
        if (record.getStatus() != null
                && TERMINAL_RECORD_STATUSES.contains(record.getStatus().toLowerCase(Locale.ROOT))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã hoàn tất hoặc đã hủy, không thể cập nhật kết quả khám");
        }
        if (org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication() != null
                && !SecurityUtils.hasRole("ADMIN")
                && !SecurityUtils.hasRole("QUAN_TRI")) {
            if (SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("BAC_SI")) {
                Long callerPersonId = SecurityUtils.getCurrentPersonId();
                if (record.getAssignedDoctorId() != null
                        && !Objects.equals(record.getAssignedDoctorId(), callerPersonId)) {
                    throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                            "Chỉ bác sĩ phụ trách hồ sơ mới có quyền cập nhật kết quả khám");
                }
                return;
            }
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN, "Không có quyền cập nhật kết quả khám");
        }
    }

    private boolean isNegative(Integer value) {
        return value != null && value < 0;
    }

    private boolean isNegative(java.math.BigDecimal value) {
        return value != null && value.signum() < 0;
    }
}
