package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.AcuteUrticariaRecord;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AcuteDiagnosisResponse {
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("record_type") private String loaiBenhAn;
    @JsonProperty("hospitalized") private Boolean nhapVien;
    @JsonProperty("diagnosed_anaphylactic_shock") private Boolean cdSocPhanVe;
    @JsonProperty("diagnosed_anaphylaxis") private Boolean cdPhanVe;
    @JsonProperty("diagnosed_severe_acute_urticaria") private Boolean cdMayDayCapNang;
    @JsonProperty("diagnosed_common_acute_urticaria") private Boolean cdMayDayCapThongThuong;
    @JsonProperty("underlying_skin_disease_history") private String tienSuBenhNenDa;
    @JsonProperty("underlying_respiratory_disease_history") private String tienSuBenhNenHoHap;
    @JsonProperty("underlying_circulatory_disease_history") private String tienSuBenhNenTuanHoan;
    @JsonProperty("cardiovascular_history_details") private String tienSuBenhTimMachGhiRo;
    @JsonProperty("chronic_gastrointestinal_history_details") private String tienSuBenhTieuHoaManTinhGhiRo;
    @JsonProperty("underlying_gastrointestinal_disease_history") private String tienSuBenhNenTieuHoa;
    @JsonProperty("suspected_trigger_group") private String nhomYeuToNghiNgo;
    @JsonProperty("suspected_trigger_this_episode") private Boolean coNghiNgoDotNay;
    @JsonProperty("suspected_trigger_name") private String tenYeuToNghiNgo;
    @JsonProperty("history_type") private String loaiTienSu;
    @JsonProperty("previous_reaction") private Boolean daTungPhanUngTruocDay;
    @JsonProperty("exposure_to_onset_duration") private String thoiGianTiepXucDenKhoiPhat;
    @JsonProperty("average_duration") private String thoiGianKeoDaiTb;
    @JsonProperty("time_since_last_episode") private String dotGanNhatCach;
    @JsonProperty("anaphylaxis_history_details") private String tienSuPhanVeGhiRo;
    @JsonProperty("allergy_history_details") private String tienSuDiUngGhiRo;
    @JsonProperty("treated_for_current_episode") private Boolean daDieuTriBenhDotNay;
    @JsonProperty("age_at_first_onset") private Integer tuoiLanDauBiBenh;
    @JsonProperty("previous_acute_urticaria_episode_count") private Integer soLanMayDayCapTruoc;
    @JsonProperty("comorbid_conditions") private String benhPhu;

    public static AcuteDiagnosisResponse from(AcuteUrticariaRecord r) {
        return AcuteDiagnosisResponse.builder()
                .recordId(r.getMedicalRecordId())
                .loaiBenhAn("CAP")
                .nhapVien(r.getHospitalized())
                .cdSocPhanVe(r.getDiagnosedAnaphylacticShock())
                .cdPhanVe(r.getDiagnosedAnaphylaxis())
                .cdMayDayCapNang(r.getDiagnosedSevereAcuteUrticaria())
                .cdMayDayCapThongThuong(r.getDiagnosedTypicalAcuteUrticaria())
                .tienSuBenhNenDa(r.getSkinComorbidityHistory())
                .tienSuBenhNenHoHap(r.getRespiratoryComorbidityHistory())
                .tienSuBenhNenTuanHoan(r.getCirculatoryComorbidityHistory())
                .tienSuBenhTimMachGhiRo(r.getCardiovascularHistoryDescription())
                .tienSuBenhTieuHoaManTinhGhiRo(r.getChronicGastrointestinalHistoryDescription())
                .tienSuBenhNenTieuHoa(r.getGastrointestinalComorbidityHistory())
                .nhomYeuToNghiNgo(r.getSuspectedTriggerGroup())
                .coNghiNgoDotNay(r.getSuspectedTriggerInCurrentEpisode())
                .tenYeuToNghiNgo(r.getSuspectedTriggerName())
                .loaiTienSu(r.getHistoryType())
                .daTungPhanUngTruocDay(r.getPreviousReaction())
                .thoiGianTiepXucDenKhoiPhat(r.getExposureToOnsetDuration() != null ? r.getExposureToOnsetDuration().toString() : null)
                .thoiGianKeoDaiTb(r.getAverageDuration() != null ? r.getAverageDuration().toString() : null)
                .dotGanNhatCach(r.getTimeSinceLastEpisode() != null ? r.getTimeSinceLastEpisode().toString() : null)
                .tienSuPhanVeGhiRo(r.getAnaphylaxisHistoryDescription())
                .tienSuDiUngGhiRo(r.getAllergyHistoryDescription())
                .daDieuTriBenhDotNay(r.getTreatedCurrentEpisode())
                .tuoiLanDauBiBenh(r.getAgeAtFirstOnset())
                .soLanMayDayCapTruoc(r.getPreviousAcuteUrticariaCount())
                .benhPhu(r.getComorbidities())
                .build();
    }
}
