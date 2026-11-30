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
public class AcuteExamFindingsResponse {

    @JsonProperty("exam_id")
    private Long examId;

    @JsonProperty("record_type")
    @Builder.Default
    private String loaiBenhAn = "CAP";

    @JsonProperty("has_wheals")
    private Boolean coSanPhu;

    @JsonProperty("has_wheal_photos")
    private Boolean coAnhSanPhu;

    @JsonIgnore
    private Boolean trieuChungDaNiemMac;

    @JsonProperty("skin_symptoms")
    private String trieuChungDaGhiRo;

    @JsonIgnore
    private Boolean trieuChungHoHap;

    @JsonProperty("respiratory_symptoms")
    private String trieuChungHoHapGhiRo;

    @JsonIgnore
    private Boolean trieuChungTuanHoan;

    @JsonProperty("cardiovascular_symptoms")
    private String trieuChungTuanHoanGhiRo;

    @JsonIgnore
    private Boolean trieuChungTieuHoa;

    @JsonProperty("gastrointestinal_symptoms")
    private String trieuChungTieuHoaGhiRo;

    @JsonProperty("vomiting_count")
    private Integer soLanNon;

    @JsonIgnore
    private String trieuChungKhac;

    @JsonProperty("respiratory_symptoms_vs_usual")
    private String respiratorySymptomsVsUsual;

    @JsonProperty("cardiovascular_symptoms_vs_usual")
    private String cardiovascularSymptomsVsUsual;

    @JsonProperty("gastrointestinal_symptoms_vs_usual")
    private String gastrointestinalSymptomsVsUsual;
}
