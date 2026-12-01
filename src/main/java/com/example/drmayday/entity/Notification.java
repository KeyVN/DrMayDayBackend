package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_thong_bao", nullable = false)
    private Long notificationId;

    @Column(name = "ma_tai_khoan", nullable = false)
    private Long accountId;

    @Column(name = "tieu_de", nullable = false, length = 255)
    private String title;

    @Column(name = "noi_dung", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "loai_thong_bao", nullable = false, length = 30)
    private String notificationType;

    @Column(name = "reference_id", length = 150)
    private String referenceId;

    @Column(name = "da_doc", nullable = false)
    @Builder.Default
    private Boolean isRead = false;

    @Column(name = "thoi_diem_tao", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_tai_khoan", referencedColumnName = "ma_tai_khoan", insertable = false, updatable = false)
    private UserAccount account;

    @PrePersist
    void beforeInsert() {
        OffsetDateTime now = OffsetDateTime.now();
        if (isRead == null) {
            isRead = false;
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
