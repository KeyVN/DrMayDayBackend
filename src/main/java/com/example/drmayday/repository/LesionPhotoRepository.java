package com.example.drmayday.repository;

import com.example.drmayday.entity.LesionPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LesionPhotoRepository extends JpaRepository<LesionPhoto, Long> {
    boolean existsByAttachmentId(Long attachmentId);
    boolean existsBySkinLesionEpisodeId(Long skinLesionEpisodeId);
    boolean existsByLesionLocationId(Long lesionLocationId);
}
