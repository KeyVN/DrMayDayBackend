package com.example.drmayday.repository;

import com.example.drmayday.entity.LabRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LabRequestRepository extends JpaRepository<LabRequest, Long> {

    List<LabRequest> findByMedicalRecordIdOrderByCreatedAtDescLabRequestIdDesc(Long medicalRecordId);
}
