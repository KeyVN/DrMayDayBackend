package com.example.drmayday.repository;

import com.example.drmayday.entity.MedicalRecordAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MedicalRecordAnswerRepository extends JpaRepository<MedicalRecordAnswer, Long> {

    List<MedicalRecordAnswer> findByMedicalRecordIdOrderByAnswerIdAsc(Long medicalRecordId);

    Optional<MedicalRecordAnswer> findByMedicalRecordIdAndQuestionId(Long medicalRecordId, String questionId);
}
