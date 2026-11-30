package com.example.drmayday.repository;

import com.example.drmayday.entity.ClassifyQuestionOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ClassifyQuestionOptionRepository extends JpaRepository<ClassifyQuestionOption, String> {

    List<ClassifyQuestionOption> findByClassifyQuestionIdInOrderByDisplayOrderAscClassifyOptionIdAsc(
            Collection<String> classifyQuestionIds);
}
