package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "classify_questions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClassifyQuestion {

    @Id
    @Column(name = "classify_question_id", nullable = false, length = 100)
    private String classifyQuestionId;

    @Column(name = "noi_dung_cau_hoi", nullable = false)
    private String questionText;

    @Column(name = "thu_tu", nullable = false)
    @Builder.Default
    private Integer displayOrder = 1;

    @Column(name = "default_template_id", length = 100)
    private String defaultTemplateId;

    @Column(name = "dang_hoat_dong", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_template_id", referencedColumnName = "template_id", insertable = false, updatable = false)
    private FormTemplate defaultTemplate;
}
