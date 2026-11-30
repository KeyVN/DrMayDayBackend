package com.example.drmayday.features.lab.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Create-or-replace payload for the lab result of one exam session. The CAP/MAN group
 * is taken from the session; sending fields of the other group is rejected (8103).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpsertLabResultsRequest {

    // ── Identification ──

    @JsonProperty("record_id")
    private Long recordId;

    @JsonProperty("exam_id")
    @JsonAlias("phien_kham_id")
    private Long phienKhamId;

    // ── Common to CAP and MAN ──

    @JsonProperty("wbc")
    private BigDecimal wbc;

    @JsonProperty("crp")
    private BigDecimal crp;

    @JsonProperty("total_ige")
    @JsonAlias("ige_toan_phan")
    private BigDecimal igeToanPhan;

    @JsonProperty("other_tests")
    @JsonAlias("xet_nghiem_khac")
    private String xetNghiemKhac;

    @JsonProperty("other_lab_notes")
    @JsonAlias("can_lam_sang_khac_ghi_chu")
    private String canLamSangKhacGhiChu;

    @JsonProperty("performed_at")
    @JsonAlias("thoi_diem_thuc_hien")
    private OffsetDateTime thoiDiemThucHien;

    // ── CAP only ──

    @JsonProperty("lymphocytes")
    @JsonAlias("lym")
    private BigDecimal lym;

    @JsonProperty("neutrophils")
    @JsonAlias("neu")
    private BigDecimal neu;

    @JsonProperty("platelets")
    @JsonAlias("plt")
    private BigDecimal plt;

    @JsonProperty("acute_tryptase")
    @JsonAlias("tryptase_cap")
    private BigDecimal tryptaseCap;

    @JsonProperty("baseline_tryptase")
    @JsonAlias("tryptase_nen")
    private BigDecimal tryptaseNen;

    // ── MAN only ──

    @JsonProperty("autologous_serum_skin_test_result")
    @JsonAlias("test_huyet_thanh_tu_than")
    private String testHuyetThanhTuThan;

    @JsonProperty("anti_tpo_ige_result")
    @JsonAlias("ige_khang_tpo_ket_qua")
    private String igeKhangTpoKetQua;

    @JsonProperty("basophil_activation_test_result")
    @JsonAlias("bat_ket_qua")
    private String batKetQua;

    @JsonProperty("anti_il24_ige_result")
    @JsonAlias("ige_khang_il24_ket_qua")
    private String igeKhangIl24KetQua;

    @JsonProperty("ana_hep2_result")
    @JsonAlias("ana_hep2")
    private String anaHep2;

    @JsonProperty("asst_wheal_diameter_mm")
    @JsonAlias("asst_duong_kinh_mm")
    private BigDecimal asstDuongKinhMm;

    @JsonProperty("eosinophils")
    @JsonAlias("eo")
    private BigDecimal eo;

    @JsonProperty("basophils")
    @JsonAlias("ba_bach_cau")
    private BigDecimal baBachCau;

    @JsonProperty("anti_tpo")
    private BigDecimal antiTpo;

    @JsonProperty("tsh")
    private BigDecimal tsh;

    @JsonProperty("ft4")
    private BigDecimal ft4;

    @JsonProperty("ft3")
    private BigDecimal ft3;

    @JsonProperty("esr_2h")
    @JsonAlias("mau_lang_2h")
    private BigDecimal mauLang2h;

    @JsonProperty("esr_1h")
    @JsonAlias("mau_lang_1h")
    private BigDecimal mauLang1h;

    @JsonProperty("thyroid_ultrasound")
    @JsonAlias("sieu_am_tuyen_giap")
    private String sieuAmTuyenGiap;
}
