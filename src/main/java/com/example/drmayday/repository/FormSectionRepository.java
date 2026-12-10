package com.example.drmayday.repository;

import com.example.drmayday.entity.FormSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface FormSectionRepository extends JpaRepository<FormSection, String> {

    List<FormSection> findByTemplateIdOrderByDisplayOrderAsc(String templateId);

    List<FormSection> findByTemplateIdInOrderByDisplayOrderAsc(Collection<String> templateIds);

    void deleteByTemplateId(String templateId);
}
