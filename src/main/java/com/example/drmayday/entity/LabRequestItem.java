package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "lab_request_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabRequestItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_hang_muc_xn", nullable = false)
    private Long labRequestItemId;

    @Column(name = "ma_phieu_yeu_cau_xn", nullable = false)
    private Long labRequestId;

    @Column(name = "ten_xet_nghiem", nullable = false, length = 255)
    private String testName;

    @Column(name = "mo_ta")
    private String description;

    @Column(name = "gia_tri_ket_qua")
    private String resultValue;

    @Column(name = "ghi_chu_ket_qua")
    private String resultNote;

    @Column(name = "ma_bac_si_ket_luan")
    private Long concludingDoctorId;

    @Column(name = "thoi_diem_co_ket_qua")
    private OffsetDateTime resultAt;

    @Column(name = "thoi_diem_tao", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_phieu_yeu_cau_xn", referencedColumnName = "ma_phieu_yeu_cau_xn", insertable = false, updatable = false)
    private LabRequest labRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_bac_si_ket_luan", referencedColumnName = "ma_nhan_vien", insertable = false, updatable = false)
    private Employee concludingDoctor;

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
