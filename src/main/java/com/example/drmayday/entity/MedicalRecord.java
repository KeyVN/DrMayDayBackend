package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "hosobenhan")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicalRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_ho_so", nullable = false) private Long medicalRecordId;
    @Column(name = "ma_benh_nhan", nullable = false) private Long patientId;
    @Column(name = "loai_benh_an", nullable = false) private String medicalRecordType;
    @Column(name = "ma_subtype_cap", insertable = false, updatable = false) private Long acuteSubtypeId;
    @Column(name = "ma_subtype_man", insertable = false, updatable = false) private Long chronicSubtypeId;
    @Column(name = "thoi_diem_kham_lan_dau") private OffsetDateTime firstVisitAt;
    @Column(name = "ngay_bat_dau_dieu_tri_ngoai_tru") private LocalDate outpatientTreatmentStartDate;
    @Column(name = "ngay_ket_thuc_dieu_tri_ngoai_tru") private LocalDate outpatientTreatmentEndDate;
    @Column(name = "chan_doan_tuyen_truoc") private String referringFacilityDiagnosis;
    @Column(name = "chan_doan_ban_dau_phong_kham") private String initialClinicDiagnosis;
    @Column(name = "ket_qua_dieu_tri_bao_hiem") private String insuranceTreatmentOutcome;
    @Column(name = "thoi_gian_khoi_phat_tuan", precision = 12, scale = 2) private BigDecimal onsetDurationWeeks;
    @Column(name = "trang_thai", nullable = false) private String status;
    @Column(name = "tien_su_gia_dinh") private String familyHistory;
    @Column(name = "tien_su_gia_dinh_ghi_ro") private String familyHistoryDescription;
    @Column(name = "da_dieu_tri_truoc_kham") private Boolean treatedBeforeVisit;
    @Column(name = "template_id", length = 100) private String templateId;
    @Column(name = "ma_bac_si_phu_trach") private Long assignedDoctorId;
    @Column(name = "dan_do") private String instructions;
    @Column(name = "thoi_diem_tao", nullable = false) private OffsetDateTime createdAt;
    @Column(name = "thoi_diem_cap_nhat", nullable = false) private OffsetDateTime updatedAt;
    @Column(name = "thoi_diem_hoan_tat") private OffsetDateTime completedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_benh_nhan", referencedColumnName = "ma_benh_nhan", insertable = false, updatable = false)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", referencedColumnName = "template_id", insertable = false, updatable = false)
    private FormTemplate formTemplate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_bac_si_phu_trach", referencedColumnName = "ma_nhan_vien", insertable = false, updatable = false)
    private Employee assignedDoctor;

    @PrePersist
    void beforeInsert() {
        OffsetDateTime now = OffsetDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null || updatedAt.isBefore(createdAt)) {
            updatedAt = createdAt;
        }
    }

    @PreUpdate
    void beforeUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}
