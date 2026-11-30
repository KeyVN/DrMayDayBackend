package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpsertAcuteExamFindingsRequest {

    @NotBlank(message = "Thiếu tham số bắt buộc: exam_id")
    @JsonProperty("exam_id")
    private String examId;

    @JsonProperty("co_san_phu") @JsonAlias("has_wheals")
    private Boolean coSanPhu;

    @JsonProperty("co_anh_san_phu") @JsonAlias("has_wheal_photos")
    private Boolean coAnhSanPhu;

    @JsonProperty("trieu_chung_da_niem_mac")
    private Boolean trieuChungDaNiemMac;

    @JsonProperty("trieu_chung_da_ghi_ro") @JsonAlias("skin_symptoms")
    private String trieuChungDaGhiRo;

    @JsonProperty("trieu_chung_ho_hap")
    private Boolean trieuChungHoHap;

    @JsonProperty("trieu_chung_ho_hap_ghi_ro") @JsonAlias("respiratory_symptoms")
    private String trieuChungHoHapGhiRo;

    @JsonProperty("trieu_chung_tuan_hoan")
    private Boolean trieuChungTuanHoan;

    @JsonProperty("trieu_chung_tuan_hoan_ghi_ro") @JsonAlias("cardiovascular_symptoms")
    private String trieuChungTuanHoanGhiRo;

    @JsonProperty("trieu_chung_tieu_hoa")
    private Boolean trieuChungTieuHoa;

    @JsonProperty("trieu_chung_tieu_hoa_ghi_ro") @JsonAlias("gastrointestinal_symptoms")
    private String trieuChungTieuHoaGhiRo;

    @JsonProperty("so_lan_non") @JsonAlias("vomiting_count")
    private Integer soLanNon;

    @JsonProperty("trieu_chung_khac")
    private String trieuChungKhac;

    @JsonProperty("respiratory_symptoms_vs_usual")
    private String respiratorySymptomsVsUsual;

    @JsonProperty("cardiovascular_symptoms_vs_usual")
    private String cardiovascularSymptomsVsUsual;

    @JsonProperty("gastrointestinal_symptoms_vs_usual")
    private String gastrointestinalSymptomsVsUsual;
}
