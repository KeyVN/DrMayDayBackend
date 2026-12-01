package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.lesion.dto.CreateLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.LesionLocationResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionLocationRequest;
import com.example.drmayday.features.lesion.service.LesionLocationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/lesion-locations")
public class LesionLocationController {

    private final LesionLocationService lesionLocationService;

    public LesionLocationController(LesionLocationService lesionLocationService) {
        this.lesionLocationService = lesionLocationService;
    }

    /** LESION_CREATE_LESION_LOCATION - Adds a location under an episode owned by the patient. */
    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<LesionLocationResponse>> createLesionLocation(
            @Valid @RequestBody(required = false) CreateLesionLocationRequest request) {
        LesionLocationResponse response = lesionLocationService.createLesionLocation(
                request != null ? request : new CreateLesionLocationRequest());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response));
    }

    /** LESION_GET_LESION_LOCATIONS - Lists locations after enforcing episode ownership. */
    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','ADMIN')")
    public ResponseEntity<BaseResponse<List<LesionLocationResponse>>> getLesionLocations(
            @RequestParam(value = "episode_id", required = false) String episodeId) {
        return ResponseEntity.ok(BaseResponse.ok(lesionLocationService.getLesionLocations(episodeId)));
    }

    /** LESION_EDIT_LESION_LOCATION - Updates supplied location fields without changing its parent. */
    @PutMapping("/{lesion_location_id}")
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<LesionLocationResponse>> editLesionLocation(
            @PathVariable("lesion_location_id") String lesionLocationId,
            @Valid @RequestBody(required = false) UpdateLesionLocationRequest request) {
        LesionLocationResponse response = lesionLocationService.editLesionLocation(
                lesionLocationId, request != null ? request : new UpdateLesionLocationRequest());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /** LESION_DELETE_LESION_LOCATION - Deletes a location only when it has no photos. */
    @DeleteMapping("/{lesion_location_id}")
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<Void>> deleteLesionLocation(
            @PathVariable("lesion_location_id") String lesionLocationId) {
        lesionLocationService.deleteLesionLocation(lesionLocationId);
        return ResponseEntity.ok(BaseResponse.success("Xóa vị trí thành công", null));
    }
}
