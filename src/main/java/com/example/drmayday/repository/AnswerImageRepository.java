package com.example.drmayday.repository;

import com.example.drmayday.entity.AnswerImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnswerImageRepository extends JpaRepository<AnswerImage, Long> {

    List<AnswerImage> findByAccountIdAndMedicalRecordIdIsNull(Long accountId);

    List<AnswerImage> findByAccountIdAndMedicalRecordIdIsNullOrderByAnswerImageIdAsc(Long accountId);

    List<AnswerImage> findByAccountIdAndMedicalRecordIdIsNullAndQuestionIdOrderByAnswerImageIdAsc(
            Long accountId, String questionId);

    List<AnswerImage> findByMedicalRecordIdOrderByAnswerImageIdAsc(Long medicalRecordId);

    List<AnswerImage> findByMedicalRecordIdOrderByCreatedAtAsc(Long medicalRecordId);

    List<AnswerImage> findByMedicalRecordIdAndQuestionIdOrderByAnswerImageIdAsc(
            Long medicalRecordId, String questionId);

    long countByMedicalRecordIdAndQuestionId(Long medicalRecordId, String questionId);

    long countByAccountIdAndMedicalRecordIdIsNullAndQuestionId(Long accountId, String questionId);

    boolean existsByAttachmentId(Long attachmentId);

    Optional<AnswerImage> findFirstByMedicalRecordIdAndQuestionIdAndAttachmentId(
            Long medicalRecordId, String questionId, Long attachmentId);

    Optional<AnswerImage> findFirstByAccountIdAndMedicalRecordIdIsNullAndQuestionIdAndAttachmentId(
            Long accountId, String questionId, Long attachmentId);
}
