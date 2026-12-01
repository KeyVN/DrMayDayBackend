package com.example.drmayday.features.lesion.service;

import com.example.drmayday.features.lesion.dto.CreateLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.LesionPhotoResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionPhotoRequest;

import java.util.List;

public interface LesionPhotoService {

    LesionPhotoResponse createLesionPhoto(CreateLesionPhotoRequest request);

    List<LesionPhotoResponse> getLesionPhotos(String locationId, String episodeId);

    LesionPhotoResponse editLesionPhoto(String id, UpdateLesionPhotoRequest request);

    void deleteLesionPhoto(String id);
}
