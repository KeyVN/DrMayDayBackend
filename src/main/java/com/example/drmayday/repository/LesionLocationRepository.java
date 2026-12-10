package com.example.drmayday.repository;

import com.example.drmayday.entity.LesionLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LesionLocationRepository extends JpaRepository<LesionLocation, Long> {
    boolean existsBySkinLesionEpisodeId(Long skinLesionEpisodeId);

    List<LesionLocation> findBySkinLesionEpisodeIdOrderByCreatedAtAscLesionLocationIdAsc(Long skinLesionEpisodeId);

    @Query("select l from LesionLocation l where l.skinLesionEpisodeId = :episodeId "
            + "order by l.onsetAt asc nulls last, l.lesionLocationId asc")
    List<LesionLocation> findByEpisodeOrdered(@Param("episodeId") Long episodeId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM LesionLocation l WHERE l.skinLesionEpisodeId = :episodeId")
    void deleteBySkinLesionEpisodeId(@Param("episodeId") Long episodeId);
}
