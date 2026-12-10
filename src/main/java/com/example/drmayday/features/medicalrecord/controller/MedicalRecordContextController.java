package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordContextService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
public class MedicalRecordContextController {
    private final MedicalRecordContextService contextService;

    public MedicalRecordContextController(MedicalRecordContextService contextService) {
        this.contextService = contextService;
    }

    /**
     * MEDICAL_RECORDS_UPSERT_ALLERGY_CONTEXT - Creates or updates suspected allergy triggers, exposure-to-onset interval, and prior reaction history for a medical record.
     *
     * @param request Allergy-onset context to save
     * @return The saved allergy context
     */
    @PutMapping("/allergy-context")
    public ResponseEntity<BaseResponse<AllergyContextResponse>> upsertAllergyContext(
            @Valid @RequestBody UpsertAllergyContextRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(contextService.upsertAllergyContext(request)));
    }

    /**
     * MEDICAL_RECORDS_UPSERT_PREVIOUS_EPISODES - Creates or updates prior chronic-urticaria episode history, including onset age, episode count, course, manifestations, and emergency or inpatient care.
     *
     * @param request Previous-episode history to save for a MAN record
     * @return The saved previous-episodes context
     */
    @PutMapping("/previous-episodes")
    public ResponseEntity<BaseResponse<PreviousEpisodesResponse>> upsertPreviousEpisodes(
            @Valid @RequestBody UpsertPreviousEpisodesRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(contextService.upsertPreviousEpisodes(request)));
    }

    /**
     * MEDICAL_RECORDS_UPSERT_INFECTION_STATUS - Creates or updates related infection symptoms, affected systems, and timing for an acute-urticaria medical record.
     *
     * @param request Infection status to save for a CAP record
     * @return The saved infection-status context
     */
    @PutMapping("/infection-status")
    public ResponseEntity<BaseResponse<InfectionStatusResponse>> upsertInfectionStatus(
            @Valid @RequestBody UpsertInfectionStatusRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(contextService.upsertInfectionStatus(request)));
    }
}
