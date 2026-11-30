package com.example.drmayday.repository;

import com.example.drmayday.entity.FormQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface FormQuestionRepository extends JpaRepository<FormQuestion, String> {

    List<FormQuestion> findBySectionIdOrderByDisplayOrderAsc(String sectionId);

    List<FormQuestion> findBySectionIdInOrderByDisplayOrderAsc(Collection<String> sectionIds);
}
