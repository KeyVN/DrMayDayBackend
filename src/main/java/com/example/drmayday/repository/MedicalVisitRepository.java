package com.example.drmayday.repository;

import com.example.drmayday.entity.MedicalVisit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MedicalVisitRepository extends JpaRepository<MedicalVisit, Long> {

    boolean existsByMedicalRecordId(Long medicalRecordId);

    Optional<MedicalVisit> findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(Long medicalRecordId);

    List<MedicalVisit> findByMedicalRecordIdInOrderByVisitNumberDescMedicalVisitIdDesc(Collection<Long> medicalRecordIds);

    @Query("SELECT COALESCE(MAX(v.visitNumber), 0) FROM MedicalVisit v WHERE v.medicalRecordId = :recordId")
    Integer findMaxVisitNumberByMedicalRecordId(@Param("recordId") Long recordId);

    List<MedicalVisit> findByMedicalRecordIdOrderByVisitNumberAsc(Long medicalRecordId);

    Page<MedicalVisit> findByMedicalRecordIdOrderByVisitNumberAsc(Long medicalRecordId, Pageable pageable);

    boolean existsByMedicalRecordIdAndVisitNumber(Long medicalRecordId, Integer visitNumber);

    @Query("SELECT v FROM MedicalVisit v JOIN v.medicalRecord r " +
           "WHERE r.patientId = :patientId ORDER BY v.visitDate DESC")
    List<MedicalVisit> findByPatientIdOrderByVisitDateDesc(@Param("patientId") Long patientId);
}
