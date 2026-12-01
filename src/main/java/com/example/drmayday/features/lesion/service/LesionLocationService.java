package com.example.drmayday.features.lesion.service;

import com.example.drmayday.features.lesion.dto.CreateLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.LesionLocationResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionLocationRequest;

import java.util.List;

public interface LesionLocationService {

    LesionLocationResponse createLesionLocation(CreateLesionLocationRequest request);

    List<LesionLocationResponse> getLesionLocations(String episodeId);

    LesionLocationResponse editLesionLocation(String id, UpdateLesionLocationRequest request);

    void deleteLesionLocation(String id);
}
