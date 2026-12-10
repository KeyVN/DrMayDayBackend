package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationResponse;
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
 * Slide 9 Tier 2 controller for managing lesion body locations under `/api/v1/lesion-locations`.
 */
@RestController
@RequestMapping("/api/v1/lesion-locations")
@RequiredArgsConstructor
public class LesionLocationController {

    private final SlideLesionTrackingService slideLesionTrackingService;

    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN','QUAN_TRI')")
    public ResponseEntity<BaseResponse<List<SlideLesionLocationResponse>>> listLocationsByEpisodeQuery(
            @RequestParam(name = "episode_id", required = false) String episodeId) {
        if (episodeId == null || episodeId.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: episode_id");
        }
        return ResponseEntity.ok(BaseResponse.ok(
                slideLesionTrackingService.listLocationsByEpisode(episodeId)));
    }

    @GetMapping("/episode/{episode_id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN','QUAN_TRI')")
    public ResponseEntity<BaseResponse<List<SlideLesionLocationResponse>>> listLocationsByEpisode(
            @PathVariable("episode_id") String episodeId) {
        return ResponseEntity.ok(BaseResponse.ok(
                slideLesionTrackingService.listLocationsByEpisode(episodeId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlideLesionLocationResponse>> createLocation(
            @Validated(SlideLesionLocationRequest.Create.class) @RequestBody SlideLesionLocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(slideLesionTrackingService.createLocation(request)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlideLesionLocationResponse>> updateLocation(
            @PathVariable("id") String id,
            @Valid @RequestBody SlideLesionLocationRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(
                slideLesionTrackingService.updateLocation(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<Void>> deleteLocation(
            @PathVariable("id") String id) {
        slideLesionTrackingService.deleteLocation(id);
        return ResponseEntity.ok(BaseResponse.success("Xóa vị trí tổn thương thành công", null));
    }
}
