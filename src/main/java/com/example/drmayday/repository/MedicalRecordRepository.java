package com.example.drmayday.repository;

import com.example.drmayday.entity.MedicalRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {

    boolean existsByPatientIdAndStatusNotIn(Long patientId, Collection<String> statuses);

    Optional<MedicalRecord> findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
            Long patientId, String medicalRecordType, Collection<String> statuses);

    Optional<MedicalRecord> findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc(
            Long patientId, Collection<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MedicalRecord m WHERE m.medicalRecordId = :recordId")
    Optional<MedicalRecord> findByIdForUpdate(@Param("recordId") Long recordId);

    @Query("""
            SELECT DISTINCT m.patientId
            FROM MedicalRecord m
            WHERE UPPER(m.medicalRecordType) = UPPER(:recordType)
              AND LOWER(m.status) IN :statuses
              AND m.patientId IS NOT NULL
            ORDER BY m.patientId ASC
            """)
    List<Long> findDistinctPatientIdsByTypeAndStatuses(
            @Param("recordType") String recordType,
            @Param("statuses") Collection<String> statuses);

    @Query("SELECT m FROM MedicalRecord m WHERE " +
           "(:patientId IS NULL OR m.patientId = :patientId) AND " +
           "(:type IS NULL OR m.medicalRecordType = :type) AND " +
           "(:status IS NULL OR m.status = :status) " +
           "ORDER BY m.firstVisitAt DESC NULLS LAST")
    Page<MedicalRecord> findFiltered(@Param("patientId") Long patientId,
                                     @Param("type") String type,
                                     @Param("status") String status,
                                     Pageable pageable);

    @Query(value = """
            SELECT m FROM MedicalRecord m
            LEFT JOIN FETCH m.patient pt
            LEFT JOIN FETCH pt.person p
            LEFT JOIN FETCH m.formTemplate t
            LEFT JOIN FETCH m.assignedDoctor doc
            LEFT JOIN FETCH doc.person dp
            WHERE m.patientId = :patientId
              AND (:status IS NULL OR m.status = :status)
            ORDER BY m.createdAt DESC, m.medicalRecordId DESC
            """,
            countQuery = """
            SELECT COUNT(m) FROM MedicalRecord m
            WHERE m.patientId = :patientId
              AND (:status IS NULL OR m.status = :status)
            """)
    Page<MedicalRecord> findByPatientForSlide(@Param("patientId") Long patientId,
                                              @Param("status") String status,
                                              Pageable pageable);

    @Query(value = """
            SELECT m FROM MedicalRecord m
            LEFT JOIN FETCH m.patient pt
            LEFT JOIN FETCH pt.person p
            LEFT JOIN FETCH m.formTemplate t
            LEFT JOIN FETCH m.assignedDoctor doc
            LEFT JOIN FETCH doc.person dp
            WHERE (:status IS NULL OR m.status = :status)
              AND (:assignedDoctorId IS NULL OR m.assignedDoctorId = :assignedDoctorId)
              AND (:patientKeyword IS NULL
                   OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:patientKeyword AS string), '%'))
                   OR (:resolvedPatientId IS NOT NULL AND m.patientId = :resolvedPatientId))
            ORDER BY m.createdAt DESC, m.medicalRecordId DESC
            """,
            countQuery = """
            SELECT COUNT(m) FROM MedicalRecord m
            LEFT JOIN m.patient pt
            LEFT JOIN pt.person p
            WHERE (:status IS NULL OR m.status = :status)
              AND (:assignedDoctorId IS NULL OR m.assignedDoctorId = :assignedDoctorId)
              AND (:patientKeyword IS NULL
                   OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:patientKeyword AS string), '%'))
                   OR (:resolvedPatientId IS NOT NULL AND m.patientId = :resolvedPatientId))
            """)
    Page<MedicalRecord> findQueueForSlide(@Param("status") String status,
                                          @Param("assignedDoctorId") Long assignedDoctorId,
                                          @Param("patientKeyword") String patientKeyword,
                                          @Param("resolvedPatientId") Long resolvedPatientId,
                                          Pageable pageable);

    @Query("""
            SELECT m FROM MedicalRecord m
            LEFT JOIN FETCH m.patient pt
            LEFT JOIN FETCH pt.person p
            LEFT JOIN FETCH m.formTemplate t
            WHERE LOWER(m.status) <> 'cancelled'
              AND (:includeAll = true
                   OR m.assignedDoctorId = :doctorId
                   OR LOWER(m.status) = 'pending')
            ORDER BY m.createdAt DESC, m.medicalRecordId DESC
            """)
    List<MedicalRecord> findActiveForDoctorSchedule(@Param("doctorId") Long doctorId,
                                                    @Param("includeAll") boolean includeAll);
}
