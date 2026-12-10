package com.example.drmayday.repository;

import com.example.drmayday.entity.LesionPhoto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LesionPhotoRepository extends JpaRepository<LesionPhoto, Long> {
    boolean existsByAttachmentId(Long attachmentId);
    boolean existsBySkinLesionEpisodeId(Long skinLesionEpisodeId);
    boolean existsByLesionLocationId(Long lesionLocationId);

    @EntityGraph(attributePaths = "attachment")
    List<LesionPhoto> findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc(Long lesionLocationId);

    @EntityGraph(attributePaths = "attachment")
    List<LesionPhoto> findBySkinLesionEpisodeIdOrderByPhotographedAtAscPhotoIdAsc(Long skinLesionEpisodeId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM LesionPhoto p WHERE p.lesionLocationId = :locationId")
    void deleteByLesionLocationId(@Param("locationId") Long locationId);

    @Modifying(flushAutomatically = true)
    @Query("""
            DELETE FROM LesionPhoto p
            WHERE p.skinLesionEpisodeId = :episodeId
               OR p.lesionLocationId IN (
                   SELECT l.lesionLocationId FROM LesionLocation l WHERE l.skinLesionEpisodeId = :episodeId
               )
            """)
    void deleteBySkinLesionEpisodeId(@Param("episodeId") Long episodeId);
}
