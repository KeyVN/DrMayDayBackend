package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPageResponse;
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

/**
 * Slide 9 Tier 1 controller for managing skin lesion episodes under `/api/v1/lesions`.
 */
@RestController
@RequestMapping("/api/v1/lesions")
@RequiredArgsConstructor
public class SlideLesionController {

    private final SlideLesionTrackingService slideLesionTrackingService;

    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN','QUAN_TRI')")
    public ResponseEntity<BaseResponse<SlideLesionPageResponse>> listEpisodes(
            @RequestParam(name = "medical_record_id", required = false) String medicalRecordId,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "size", required = false) Integer size) {
        int resolvedLimit = limit != null ? limit : (size != null ? size : 20);
        return ResponseEntity.ok(BaseResponse.ok(
                slideLesionTrackingService.listEpisodes(medicalRecordId, page, resolvedLimit)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlideLesionEpisodeResponse>> createEpisode(
            @Validated(SlideLesionEpisodeRequest.Create.class) @RequestBody SlideLesionEpisodeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(slideLesionTrackingService.createEpisode(request)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN','QUAN_TRI')")
    public ResponseEntity<BaseResponse<SlideLesionEpisodeResponse>> getEpisode(
            @PathVariable("id") String id) {
        return ResponseEntity.ok(BaseResponse.ok(slideLesionTrackingService.getEpisode(id)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlideLesionEpisodeResponse>> updateEpisode(
            @PathVariable("id") String id,
            @Valid @RequestBody SlideLesionEpisodeRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(slideLesionTrackingService.updateEpisode(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<Void>> deleteEpisode(
            @PathVariable("id") String id) {
        slideLesionTrackingService.deleteEpisode(id);
        return ResponseEntity.ok(BaseResponse.success("Xóa đợt tổn thương thành công", null));
    }
}
