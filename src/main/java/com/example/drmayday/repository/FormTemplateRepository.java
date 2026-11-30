package com.example.drmayday.repository;

import com.example.drmayday.entity.FormTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FormTemplateRepository extends JpaRepository<FormTemplate, String> {

    List<FormTemplate> findByActiveTrueOrderByTemplateIdAsc();

    Optional<FormTemplate> findByTemplateId(String templateId);
}
