package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "form_question_options")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormQuestionOption {

    @Id
    @Column(name = "option_id", nullable = false, length = 100)
    private String optionId;

    @Column(name = "question_id", nullable = false, length = 100)
    private String questionId;

    @Column(name = "gia_tri_lua_chon", nullable = false, length = 150)
    private String optionValue;

    @Column(name = "nhan_hien_thi", nullable = false, length = 255)
    private String optionLabel;

    @Column(name = "kich_hoat_tai_anh", nullable = false)
    @Builder.Default
    private Boolean triggerImageUpload = false;

    @Column(name = "thu_tu", nullable = false)
    @Builder.Default
    private Integer displayOrder = 1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", referencedColumnName = "question_id", insertable = false, updatable = false)
    private FormQuestion question;
}
