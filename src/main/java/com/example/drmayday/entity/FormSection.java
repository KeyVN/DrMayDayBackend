package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "form_sections")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormSection {

    @Id
    @Column(name = "section_id", nullable = false, length = 100)
    private String sectionId;

    @Column(name = "template_id", nullable = false, length = 100)
    private String templateId;

    @Column(name = "tieu_de", nullable = false, length = 255)
    private String title;

    @Column(name = "mo_ta")
    private String description;

    @Column(name = "doi_tuong_dien", nullable = false, length = 20)
    private String filledBy;

    @Column(name = "thu_tu", nullable = false)
    @Builder.Default
    private Integer displayOrder = 1;

    @Column(name = "bat_buoc", nullable = false)
    @Builder.Default
    private Boolean required = false;

    @Column(name = "thoi_diem_tao", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", referencedColumnName = "template_id", insertable = false, updatable = false)
    private FormTemplate template;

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
