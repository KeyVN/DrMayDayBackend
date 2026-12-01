package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.lesion.dto.CreateLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.LesionPhotoResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionPhotoRequest;
import com.example.drmayday.features.lesion.service.LesionPhotoService;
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
@RequestMapping("/api/v1/lesion-photos")
public class LesionPhotoController {

    private final LesionPhotoService lesionPhotoService;

    public LesionPhotoController(LesionPhotoService lesionPhotoService) {
        this.lesionPhotoService = lesionPhotoService;
    }

    /** LESION_CREATE_LESION_PHOTO - Links an uploaded image to its episode or location. */
    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<LesionPhotoResponse>> createLesionPhoto(
            @Valid @RequestBody(required = false) CreateLesionPhotoRequest request) {
        LesionPhotoResponse response = lesionPhotoService.createLesionPhoto(
                request != null ? request : new CreateLesionPhotoRequest());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response));
    }

    /** LESION_GET_LESION_PHOTOS - Lists photos filtered by episode and/or location. */
    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','ADMIN')")
    public ResponseEntity<BaseResponse<List<LesionPhotoResponse>>> getLesionPhotos(
            @RequestParam(value = "location_id", required = false) String locationId,
            @RequestParam(value = "episode_id", required = false) String episodeId) {
        return ResponseEntity.ok(BaseResponse.ok(lesionPhotoService.getLesionPhotos(locationId, episodeId)));
    }

    /** LESION_EDIT_LESION_PHOTO - Updates clinical photo fields without changing its file or parents. */
    @PutMapping("/{photo_id}")
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<LesionPhotoResponse>> editLesionPhoto(
            @PathVariable("photo_id") String photoId,
            @Valid @RequestBody(required = false) UpdateLesionPhotoRequest request) {
        LesionPhotoResponse response = lesionPhotoService.editLesionPhoto(
                photoId, request != null ? request : new UpdateLesionPhotoRequest());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /** LESION_DELETE_LESION_PHOTO - Deletes clinical metadata without removing the attachment. */
    @DeleteMapping("/{photo_id}")
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<Void>> deleteLesionPhoto(@PathVariable("photo_id") String photoId) {
        lesionPhotoService.deleteLesionPhoto(photoId);
        return ResponseEntity.ok(BaseResponse.success("Xóa ảnh tổn thương thành công", null));
    }
}
