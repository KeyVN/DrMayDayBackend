package com.example.drmayday.repository;

import com.example.drmayday.entity.Prescription;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    @Query("SELECT p FROM Prescription p WHERE " +
           "(:medicalRecordId IS NULL OR p.medicalRecordId = :medicalRecordId) AND " +
           "(:status IS NULL OR p.prescriptionStatus = :status) AND " +
           "(:prescribedFrom IS NULL OR p.prescriptionDate >= :prescribedFrom) AND " +
           "(:prescribedTo IS NULL OR p.prescriptionDate <= :prescribedTo) AND " +
           "(:patientId IS NULL OR p.medicalRecord.patientId = :patientId)")
    Page<Prescription> findFiltered(@Param("medicalRecordId") Long medicalRecordId,
                                    @Param("status") String status,
                                    @Param("prescribedFrom") LocalDate prescribedFrom,
                                    @Param("prescribedTo") LocalDate prescribedTo,
                                    @Param("patientId") Long patientId,
                                    Pageable pageable);
}
