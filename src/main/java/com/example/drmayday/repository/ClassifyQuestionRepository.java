package com.example.drmayday.repository;

import com.example.drmayday.entity.ClassifyQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClassifyQuestionRepository extends JpaRepository<ClassifyQuestion, String> {

    List<ClassifyQuestion> findByActiveTrueOrderByDisplayOrderAscClassifyQuestionIdAsc();
}
