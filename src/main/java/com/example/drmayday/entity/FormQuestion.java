package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

@Entity
@Table(name = "form_questions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormQuestion {

    @Id
    @Column(name = "question_id", nullable = false, length = 100)
    private String questionId;

    @Column(name = "section_id", nullable = false, length = 100)
    private String sectionId;

    @Column(name = "noi_dung_cau_hoi", nullable = false)
    private String questionText;

    @Column(name = "loai_cau_hoi", nullable = false, length = 30)
    private String questionType;

    @Column(name = "cho_phep_anh", nullable = false)
    @Builder.Default
    private Boolean allowImage = false;

    @Column(name = "bat_buoc", nullable = false)
    @Builder.Default
    private Boolean required = false;

    @Column(name = "thu_tu", nullable = false)
    @Builder.Default
    private Integer displayOrder = 1;

    @Column(name = "goi_y_nhap", length = 255)
    private String placeholder;

    @Column(name = "huong_dan_phu")
    private String helpText;

    @Column(name = "parent_question_id", length = 100)
    private String parentQuestionId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "show_if_answer", columnDefinition = "jsonb")
    private String showIfAnswer;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "condition_rules", columnDefinition = "jsonb")
    private String conditionRules;

    @Column(name = "so_anh_toi_da")
    private Integer maxImages;

    @Column(name = "thoi_diem_tao", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", referencedColumnName = "section_id", insertable = false, updatable = false)
    private FormSection section;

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
