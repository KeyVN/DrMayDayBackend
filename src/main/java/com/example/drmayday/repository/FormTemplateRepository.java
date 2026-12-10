package com.example.drmayday.repository;

import com.example.drmayday.entity.FormTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FormTemplateRepository extends JpaRepository<FormTemplate, String> {

    List<FormTemplate> findByActiveTrueOrderByTemplateIdAsc();

    List<FormTemplate> findAllByOrderByTemplateIdAsc();

    Optional<FormTemplate> findByTemplateId(String templateId);

    @Query("SELECT COUNT(m) > 0 FROM MedicalRecord m WHERE m.templateId = :templateId")
    boolean existsMedicalRecordReference(@Param("templateId") String templateId);
}
