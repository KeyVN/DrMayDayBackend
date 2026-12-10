package com.example.drmayday.features.lesion.service;

import com.example.drmayday.features.lesion.dto.CreateLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.LesionPhotoResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionPhotoRequest;

import java.util.List;

public interface LesionPhotoService {

    /** LESION_CREATE_LESION_PHOTO - Links an uploaded image to an accessible episode or location. */
    LesionPhotoResponse createLesionPhoto(CreateLesionPhotoRequest request);

    /** LESION_GET_LESION_PHOTOS - Lists photos filtered by an accessible episode and/or location. */
    List<LesionPhotoResponse> getLesionPhotos(String locationId, String episodeId);

    /** LESION_EDIT_LESION_PHOTO - Updates clinical photo fields without changing file or parent links. */
    LesionPhotoResponse editLesionPhoto(String id, UpdateLesionPhotoRequest request);

    /** LESION_DELETE_LESION_PHOTO - Deletes clinical metadata without deleting the attachment file. */
    void deleteLesionPhoto(String id);
}
