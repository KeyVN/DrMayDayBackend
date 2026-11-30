package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "classify_question_options")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClassifyQuestionOption {

    @Id
    @Column(name = "classify_option_id", nullable = false, length = 100)
    private String classifyOptionId;

    @Column(name = "classify_question_id", nullable = false, length = 100)
    private String classifyQuestionId;

    @Column(name = "gia_tri_lua_chon", nullable = false, length = 150)
    private String optionValue;

    @Column(name = "nhan_hien_thi", nullable = false, length = 255)
    private String optionLabel;

    @Column(name = "target_template_id", length = 100)
    private String targetTemplateId;

    @Column(name = "thu_tu", nullable = false)
    @Builder.Default
    private Integer displayOrder = 1;

    @Column(name = "uu_tien_phan_loai", nullable = false)
    @Builder.Default
    private Integer priority = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "classify_question_id", referencedColumnName = "classify_question_id", insertable = false, updatable = false)
    private ClassifyQuestion classifyQuestion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_template_id", referencedColumnName = "template_id", insertable = false, updatable = false)
    private FormTemplate targetTemplate;
}
