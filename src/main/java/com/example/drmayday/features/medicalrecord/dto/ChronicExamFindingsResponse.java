package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChronicExamFindingsResponse {

    @JsonProperty("exam_id")
    private Long examId;

    @JsonProperty("record_type")
    @Builder.Default
    private String loaiBenhAn = "MAN";

    @JsonProperty("currently_has_wheals")
    private Boolean hienTaiCoSanPhu;

    @JsonIgnore
    private Boolean coAnhSanPhu;

    @JsonProperty("spontaneous_urticaria_predominant")
    private Boolean uuTheNgauNhien;

    @JsonIgnore
    private String thoiGianTonTaiSanPhu;

    @JsonProperty("angioedema_during_episode")
    private Boolean trongDotCoPhuMach;

    @JsonProperty("currently_has_angioedema")
    private Boolean hienTaiCoPhuMach;

    @JsonIgnore
    private Boolean coAnhPhuMach;

    @JsonProperty("eyelid_swelling")
    private Boolean phuViTriMat;

    @JsonProperty("lip_swelling")
    private Boolean phuViTriMoi;

    @JsonProperty("tongue_swelling")
    private Boolean phuViTriLuoi;

    @JsonProperty("laryngeal_swelling")
    private Boolean phuViTriThanhQuan;

    @JsonIgnore
    private Boolean phuViTriBanTayChan;

    @JsonProperty("genital_swelling")
    private Boolean phuViTriBoPhanSinhDuc;

    @JsonProperty("swelling_at_other_sites")
    private Boolean phuViTriKhac;

    @JsonProperty("other_swelling_site_details")
    private String phuViTriKhacGhiRo;

    @JsonProperty("angioedema_duration_without_medication")
    private String thoiGianTonTaiPhuMach;

    @JsonProperty("aas7_score")
    private Integer diemAas7;

    @JsonProperty("follow_up_diagnosis")
    private String chanDoanTaiKham;

    @JsonProperty("wheal_locations") private String whealLocations;
    @JsonProperty("wheal_exacerbating_factors") private String whealExacerbatingFactors;
    @JsonProperty("wheal_occurrence_context") private String whealOccurrenceContext;
    @JsonProperty("angioedema_episode_count") private Integer angioedemaEpisodeCount;
    @JsonProperty("angioedema_occurrence_context") private String angioedemaOccurrenceContext;
    @JsonProperty("severe_angioedema_hospitalization_count") private Integer severeAngioedemaHospitalizationCount;
    @JsonProperty("angioedema_duration_with_medication") private String angioedemaDurationWithMedication;
    @JsonProperty("angioedema_side") private String angioedemaSide;
    @JsonProperty("spontaneous_urticaria_duration_weeks") private java.math.BigDecimal spontaneousUrticariaDurationWeeks;
    @JsonProperty("inducible_urticaria_predominant") private Boolean inducibleUrticariaPredominant;
    @JsonProperty("inducible_urticaria_duration_weeks") private java.math.BigDecimal inducibleUrticariaDurationWeeks;
    @JsonProperty("equivalent_urticaria_pattern") private Boolean equivalentUrticariaPattern;
    @JsonProperty("urticaria_pattern_unknown") private Boolean urticariaPatternUnknown;
    @JsonProperty("onset_order_relative_to_wheals") private String onsetOrderRelativeToWheals;
    @JsonProperty("angioedema_within_last_week") private Boolean angioedemaWithinLastWeek;
    @JsonProperty("occurrence_interval") private String occurrenceInterval;
    @JsonProperty("other_facial_swelling") private Boolean otherFacialSwelling;
    @JsonProperty("foot_swelling") private Boolean footSwelling;
    @JsonProperty("hand_swelling") private Boolean handSwelling;
    @JsonProperty("other_organ_abnormalities") private Boolean otherOrganAbnormalities;
    @JsonProperty("other_organ_abnormality_details") private String otherOrganAbnormalityDetails;
}
