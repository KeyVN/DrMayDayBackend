package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "answer_images")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnswerImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_anh_cau_tra_loi", nullable = false)
    private Long answerImageId;

    @Column(name = "ma_ho_so")
    private Long medicalRecordId;

    @Column(name = "ma_tai_khoan", nullable = false)
    private Long accountId;

    @Column(name = "question_id", nullable = false, length = 100)
    private String questionId;

    @Column(name = "option_value", length = 150)
    private String optionValue;

    @Column(name = "ma_tep_dinh_kem", nullable = false)
    private Long attachmentId;

    @Column(name = "thoi_diem_tao", nullable = false)
    private OffsetDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_ho_so", referencedColumnName = "ma_ho_so", insertable = false, updatable = false)
    private MedicalRecord medicalRecord;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_tai_khoan", referencedColumnName = "ma_tai_khoan", insertable = false, updatable = false)
    private UserAccount userAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", referencedColumnName = "question_id", insertable = false, updatable = false)
    private FormQuestion question;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_tep_dinh_kem", referencedColumnName = "ma_tep_dinh_kem", insertable = false, updatable = false)
    private Attachment attachment;

    @PrePersist
    void beforeInsert() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }
}
