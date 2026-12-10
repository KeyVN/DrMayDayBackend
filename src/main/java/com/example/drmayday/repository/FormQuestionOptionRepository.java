package com.example.drmayday.repository;

import com.example.drmayday.entity.FormQuestionOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface FormQuestionOptionRepository extends JpaRepository<FormQuestionOption, String> {

    List<FormQuestionOption> findByQuestionIdOrderByDisplayOrderAsc(String questionId);

    List<FormQuestionOption> findByQuestionIdInOrderByDisplayOrderAsc(Collection<String> questionIds);

    void deleteByQuestionId(String questionId);

    void deleteByQuestionIdIn(Collection<String> questionIds);
}
