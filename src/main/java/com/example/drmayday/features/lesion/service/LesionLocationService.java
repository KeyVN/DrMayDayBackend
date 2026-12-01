package com.example.drmayday.features.lesion.service;

import com.example.drmayday.features.lesion.dto.CreateLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.LesionLocationResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionLocationRequest;

import java.util.List;

public interface LesionLocationService {

    /** LESION_CREATE_LESION_LOCATION - Creates a body location under an episode owned by the patient. */
    LesionLocationResponse createLesionLocation(CreateLesionLocationRequest request);

    /** LESION_GET_LESION_LOCATIONS - Lists locations under an accessible episode. */
    List<LesionLocationResponse> getLesionLocations(String episodeId);

    /** LESION_EDIT_LESION_LOCATION - Updates supplied location fields without changing its parent. */
    LesionLocationResponse editLesionLocation(String id, UpdateLesionLocationRequest request);

    /** LESION_DELETE_LESION_LOCATION - Deletes a location only when it has no photos. */
    void deleteLesionLocation(String id);
}
