package com.example.drmayday.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "user_notification_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserNotificationSetting {

    @Id
    @Column(name = "ma_tai_khoan", nullable = false)
    private Long accountId;

    @Column(name = "nhac_lich_hen", nullable = false)
    @Builder.Default
    private Boolean appointmentReminderEnabled = true;

    @Column(name = "ket_qua_xet_nghiem", nullable = false)
    @Builder.Default
    private Boolean labResultEnabled = true;

    @Column(name = "nhac_cham_uas7", nullable = false)
    @Builder.Default
    private Boolean uas7ReminderEnabled = true;

    @Column(name = "am_thanh_thong_bao", nullable = false)
    @Builder.Default
    private Boolean soundEnabled = true;

    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_tai_khoan", referencedColumnName = "ma_tai_khoan", insertable = false, updatable = false)
    private UserAccount account;

    @PrePersist
    void beforeInsert() {
        if (appointmentReminderEnabled == null) {
            appointmentReminderEnabled = true;
        }
        if (labResultEnabled == null) {
            labResultEnabled = true;
        }
        if (uas7ReminderEnabled == null) {
            uas7ReminderEnabled = true;
        }
        if (soundEnabled == null) {
            soundEnabled = true;
        }
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
    }

    @PreUpdate
    void beforeUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}
