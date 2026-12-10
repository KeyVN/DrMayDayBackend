package com.example.drmayday.features.uas7.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.uas7.dto.CreateUas7CycleRequest;
import com.example.drmayday.features.uas7.dto.CreateUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.SlideSubmitUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.SlideUas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.SlideUas7HistoryEntryResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleDetailResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleResponse;
import com.example.drmayday.features.uas7.dto.Uas7DailyScoreResponse;
import com.example.drmayday.features.uas7.dto.Uas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.Uas7ScoreResponse;
import com.example.drmayday.features.uas7.dto.UpdateUas7CycleStatusRequest;
import com.example.drmayday.features.uas7.dto.UpdateUas7DailyScoreRequest;
import com.example.drmayday.features.uas7.service.Uas7Service;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class Uas7Controller {

    private final Uas7Service uas7Service;

    @GetMapping("/uas7-scores/eligibility")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<Uas7EligibilityResponse>> checkUas7Eligibility() {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.checkEligibility()));
    }

    @PostMapping("/uas7-scores")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<Uas7ScoreResponse>> createUas7Score(
            @Valid @RequestBody CreateUas7ScoreRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(uas7Service.createScore(req)));
    }

    /**
     * UAS7_SCORE_UPDATE_DAILY_SCORE - Updates supplied HSS7, ISS7, medication-adherence, or daily-status fields without changing the score date or cycle day.
     */
    @PutMapping("/uas7-scores/{uas7_score_id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<Uas7DailyScoreResponse>> updateDailyScore(
            @PathVariable("uas7_score_id") Long uas7ScoreId,
            @Valid @RequestBody UpdateUas7DailyScoreRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.updateDailyScore(uas7ScoreId, request)));
    }

    @GetMapping("/uas7-scores/patient/{patient_id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<Uas7ScoreResponse>>> getUas7ScoresByPatient(
            @PathVariable("patient_id") String patientId,
            @RequestParam(name = "from_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(name = "to_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(name = "cycle_id", required = false) String cycleId) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.getPatientScores(patientId, fromDate, toDate, cycleId)));
    }

    @PostMapping("/patients/{patient_id}/uas7-cycles")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','ADMIN')")
    public ResponseEntity<BaseResponse<Uas7CycleResponse>> createUas7Cycle(
            @PathVariable("patient_id") String patientId,
            @Valid @RequestBody CreateUas7CycleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(uas7Service.createCycle(patientId, req)));
    }

    @GetMapping("/patients/{patient_id}/uas7-cycles")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<Uas7CycleResponse>>> getUas7CyclesByPatient(
            @PathVariable("patient_id") String patientId) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.getPatientCycles(patientId)));
    }

    @GetMapping("/uas7-cycles/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<Uas7CycleDetailResponse>> getUas7CycleDetail(
            @PathVariable("id") String id) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.getCycleDetail(id)));
    }

    @PutMapping("/uas7-cycles/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','ADMIN')")
    public ResponseEntity<BaseResponse<Uas7CycleResponse>> updateUas7CycleStatus(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateUas7CycleStatusRequest req) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.updateCycleStatus(id, req)));
    }

    @GetMapping("/uas7/eligibility")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<SlideUas7EligibilityResponse>> checkSlideUas7Eligibility(
            @RequestParam(name = "patient_id", required = false) String patientId) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.checkSlideEligibility(patientId)));
    }

    @PostMapping("/uas7/scores")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlideUas7HistoryEntryResponse>> submitSlideUas7Score(
            @Valid @RequestBody SlideSubmitUas7ScoreRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(uas7Service.submitSlideScore(req)));
    }

    @GetMapping("/uas7/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<SlideUas7HistoryEntryResponse>>> getSlideUas7History(
            @RequestParam(name = "medical_record_id", required = false) String medicalRecordId,
            @RequestParam(name = "patient_id", required = false) String patientId,
            @RequestParam(name = "from_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(name = "to_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ResponseEntity.ok(BaseResponse.ok(
                uas7Service.getSlideHistory(medicalRecordId, patientId, fromDate, toDate)));
    }
}
