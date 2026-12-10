package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "khoa")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_khoa", nullable = false)
    private Long departmentId;

    @Column(name = "ma_chi_nhanh", nullable = false)
    private Long branchId;

    @Column(name = "ten_khoa", nullable = false, length = 150)
    private String name;

    @Column(name = "mo_ta")
    private String description;

    @Column(name = "dang_hoat_dong", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "thoi_diem_tao", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_chi_nhanh", referencedColumnName = "ma_chi_nhanh", insertable = false, updatable = false)
    private Branch branch;

    @PrePersist
    void beforeInsert() {
        OffsetDateTime now = OffsetDateTime.now();
        if (active == null) {
            active = true;
        }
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
