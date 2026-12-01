package com.example.drmayday.features.lesion.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.lesion.dto.CreateLesionEpisodeRequest;
import com.example.drmayday.features.lesion.dto.LesionEpisodeResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionEpisodeRequest;
import com.example.drmayday.features.lesion.service.LesionEpisodeService;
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
@RequestMapping("/api/v1/lesion-episodes")
public class LesionEpisodeController {

    private final LesionEpisodeService lesionEpisodeService;

    public LesionEpisodeController(LesionEpisodeService lesionEpisodeService) {
        this.lesionEpisodeService = lesionEpisodeService;
    }

    /** LESION_CREATE_LESION_EPISODE - Creates an episode for the authenticated patient. */
    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<LesionEpisodeResponse>> createLesionEpisode(
            @Valid @RequestBody(required = false) CreateLesionEpisodeRequest req) {
        LesionEpisodeResponse response = lesionEpisodeService.createLesionEpisode(
                req != null ? req : new CreateLesionEpisodeRequest());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response));
    }

    /** LESION_GET_MY_LESION_EPISODES - Lists episodes for the caller or an authorized staff query. */
    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','ADMIN')")
    public ResponseEntity<BaseResponse<List<LesionEpisodeResponse>>> getMyLesionEpisodes(
            @RequestParam(value = "chronic_record_id", required = false) String chronicRecordId) {
        List<LesionEpisodeResponse> response = lesionEpisodeService.getMyLesionEpisodes(chronicRecordId);
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /** LESION_GET_LESION_EPISODE - Returns a lesion episode after enforcing patient ownership. */
    @GetMapping("/{lesion_episode_id}")
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','ADMIN')")
    public ResponseEntity<BaseResponse<LesionEpisodeResponse>> getLesionEpisode(
            @PathVariable("lesion_episode_id") String lesionEpisodeId) {
        LesionEpisodeResponse response = lesionEpisodeService.getLesionEpisode(lesionEpisodeId);
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /** LESION_EDIT_LESION_EPISODE - Updates supplied episode fields for its patient owner. */
    @PutMapping("/{lesion_episode_id}")
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<LesionEpisodeResponse>> editLesionEpisode(
            @PathVariable("lesion_episode_id") String lesionEpisodeId,
            @Valid @RequestBody(required = false) UpdateLesionEpisodeRequest req) {
        LesionEpisodeResponse response = lesionEpisodeService.editLesionEpisode(
                lesionEpisodeId, req != null ? req : new UpdateLesionEpisodeRequest());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /** LESION_DELETE_LESION_EPISODE - Deletes an episode only when it has no child data. */
    @DeleteMapping("/{lesion_episode_id}")
    @PreAuthorize("hasAnyRole('PATIENT')")
    public ResponseEntity<BaseResponse<Void>> deleteLesionEpisode(
            @PathVariable("lesion_episode_id") String lesionEpisodeId) {
        lesionEpisodeService.deleteLesionEpisode(lesionEpisodeId);
        return ResponseEntity.ok(BaseResponse.success("Xóa đợt tổn thương thành công", null));
    }
}
