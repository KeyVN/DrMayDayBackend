package com.example.drmayday.features.lesion.service;

import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPageResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoResponse;

import java.util.List;

/**
 * Slide 9 three-tier skin lesion tracking service (Episode -> Location -> Photo).
 */
public interface SlideLesionTrackingService {

    SlideLesionPageResponse listEpisodes(String medicalRecordId, int page, int limit);

    SlideLesionEpisodeResponse createEpisode(SlideLesionEpisodeRequest request);

    SlideLesionEpisodeResponse getEpisode(String episodeId);

    SlideLesionEpisodeResponse updateEpisode(String episodeId, SlideLesionEpisodeRequest request);

    void deleteEpisode(String episodeId);

    List<SlideLesionLocationResponse> listLocationsByEpisode(String episodeId);

    SlideLesionLocationResponse createLocation(SlideLesionLocationRequest request);

    SlideLesionLocationResponse updateLocation(String locationId, SlideLesionLocationRequest request);

    void deleteLocation(String locationId);

    List<SlideLesionPhotoResponse> listPhotosByLocation(String locationId);

    List<SlideLesionPhotoResponse> listPhotosByEpisode(String episodeId);

    SlideLesionPhotoResponse createPhoto(SlideLesionPhotoRequest request);

    SlideLesionPhotoResponse updatePhoto(String photoId, SlideLesionPhotoRequest request);

    void deletePhoto(String photoId);
}
