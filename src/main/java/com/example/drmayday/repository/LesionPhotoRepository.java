package com.example.drmayday.repository;

import com.example.drmayday.entity.LesionPhoto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LesionPhotoRepository extends JpaRepository<LesionPhoto, Long> {
    boolean existsByAttachmentId(Long attachmentId);
    boolean existsBySkinLesionEpisodeId(Long skinLesionEpisodeId);
    boolean existsByLesionLocationId(Long lesionLocationId);

    @EntityGraph(attributePaths = "attachment")
    List<LesionPhoto> findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc(Long lesionLocationId);

    @EntityGraph(attributePaths = "attachment")
    List<LesionPhoto> findBySkinLesionEpisodeIdOrderByPhotographedAtAscPhotoIdAsc(Long skinLesionEpisodeId);
}
