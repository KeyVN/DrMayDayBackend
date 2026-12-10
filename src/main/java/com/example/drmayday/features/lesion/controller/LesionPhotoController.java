package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoResponse;
import com.example.drmayday.features.lesion.service.SlideLesionTrackingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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

/**
 * Slide 9 Tier 3 controller for managing lesion progress photos under `/api/v1/lesion-photos`.
 */
@RestController
@RequestMapping("/api/v1/lesion-photos")
@RequiredArgsConstructor
public class LesionPhotoController {

    private final SlideLesionTrackingService slideLesionTrackingService;

    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN','QUAN_TRI')")
    public ResponseEntity<BaseResponse<List<SlideLesionPhotoResponse>>> listPhotosByQuery(
            @RequestParam(name = "location_id", required = false) String locationId,
            @RequestParam(name = "episode_id", required = false) String episodeId) {
        if (locationId != null && !locationId.isBlank()) {
            return ResponseEntity.ok(BaseResponse.ok(
                    slideLesionTrackingService.listPhotosByLocation(locationId)));
        }
        if (episodeId != null && !episodeId.isBlank()) {
            return ResponseEntity.ok(BaseResponse.ok(
                    slideLesionTrackingService.listPhotosByEpisode(episodeId)));
        }
        throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                "Thiếu tham số bắt buộc: location_id hoặc episode_id");
    }

    @GetMapping("/location/{location_id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN','QUAN_TRI')")
    public ResponseEntity<BaseResponse<List<SlideLesionPhotoResponse>>> listPhotosByLocation(
            @PathVariable("location_id") String locationId) {
        return ResponseEntity.ok(BaseResponse.ok(
                slideLesionTrackingService.listPhotosByLocation(locationId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlideLesionPhotoResponse>> createPhoto(
            @Validated(SlideLesionPhotoRequest.Create.class) @RequestBody SlideLesionPhotoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(slideLesionTrackingService.createPhoto(request)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlideLesionPhotoResponse>> updatePhoto(
            @PathVariable("id") String id,
            @Valid @RequestBody SlideLesionPhotoRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(
                slideLesionTrackingService.updatePhoto(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<Void>> deletePhoto(
            @PathVariable("id") String id) {
        slideLesionTrackingService.deletePhoto(id);
        return ResponseEntity.ok(BaseResponse.success("Xóa ảnh tổn thương thành công", null));
    }
}
