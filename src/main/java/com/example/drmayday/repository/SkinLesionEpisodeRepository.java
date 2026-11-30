package com.example.drmayday.repository;

import com.example.drmayday.entity.SkinLesionEpisode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SkinLesionEpisodeRepository extends JpaRepository<SkinLesionEpisode, Long> {

    @Query("SELECT e FROM SkinLesionEpisode e WHERE e.patientId = :patientId ORDER BY e.onsetAt DESC NULLS LAST, e.skinLesionEpisodeId DESC")
    List<SkinLesionEpisode> findByPatientIdOrderByOnsetAtDesc(@Param("patientId") Long patientId);

    @Query("SELECT e FROM SkinLesionEpisode e WHERE e.patientId = :patientId AND e.chronicMedicalRecordId = :chronicRecordId ORDER BY e.onsetAt DESC NULLS LAST, e.skinLesionEpisodeId DESC")
    List<SkinLesionEpisode> findByPatientIdAndChronicMedicalRecordIdOrderByOnsetAtDesc(@Param("patientId") Long patientId, @Param("chronicRecordId") Long chronicRecordId);

    @Query("SELECT e FROM SkinLesionEpisode e WHERE e.chronicMedicalRecordId = :chronicRecordId ORDER BY e.onsetAt DESC NULLS LAST, e.skinLesionEpisodeId DESC")
    List<SkinLesionEpisode> findByChronicMedicalRecordIdOrderByOnsetAtDesc(@Param("chronicRecordId") Long chronicRecordId);

    @Query("SELECT e FROM SkinLesionEpisode e ORDER BY e.onsetAt DESC NULLS LAST, e.skinLesionEpisodeId DESC")
    List<SkinLesionEpisode> findAllOrderByOnsetAtDesc();

    @Query(value = """
            SELECT e FROM SkinLesionEpisode e
            WHERE e.medicalRecordId = :recordId OR e.chronicMedicalRecordId = :recordId
            ORDER BY e.onsetAt DESC NULLS LAST, e.skinLesionEpisodeId DESC
            """,
            countQuery = """
            SELECT COUNT(e) FROM SkinLesionEpisode e
            WHERE e.medicalRecordId = :recordId OR e.chronicMedicalRecordId = :recordId
            """)
    Page<SkinLesionEpisode> findByRecordIdForSlide(@Param("recordId") Long recordId, Pageable pageable);

    @Query(value = """
            SELECT e FROM SkinLesionEpisode e
            ORDER BY e.onsetAt DESC NULLS LAST, e.skinLesionEpisodeId DESC
            """,
            countQuery = """
            SELECT COUNT(e) FROM SkinLesionEpisode e
            """)
    Page<SkinLesionEpisode> findAllForSlide(Pageable pageable);
}
