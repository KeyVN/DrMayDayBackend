package com.example.drmayday.repository;

import com.example.drmayday.entity.FormQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FormQuestionRepository extends JpaRepository<FormQuestion, String> {

    List<FormQuestion> findBySectionIdOrderByDisplayOrderAsc(String sectionId);

    List<FormQuestion> findBySectionIdInOrderByDisplayOrderAsc(Collection<String> sectionIds);

    boolean existsByParentQuestionId(String parentQuestionId);

    List<FormQuestion> findByParentQuestionId(String parentQuestionId);

    List<FormQuestion> findByParentQuestionIdIn(Collection<String> parentQuestionIds);

    void deleteBySectionId(String sectionId);

    void deleteBySectionIdIn(Collection<String> sectionIds);

    @Query("SELECT COUNT(a) > 0 FROM MedicalRecordAnswer a WHERE a.questionId IN :questionIds")
    boolean existsAnswerReference(@Param("questionIds") Collection<String> questionIds);

    @Query("SELECT COUNT(img) > 0 FROM AnswerImage img WHERE img.questionId IN :questionIds")
    boolean existsAnswerImageReference(@Param("questionIds") Collection<String> questionIds);
}
