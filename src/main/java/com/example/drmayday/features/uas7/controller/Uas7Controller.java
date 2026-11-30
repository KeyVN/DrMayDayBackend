package com.example.drmayday.features.uas7.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.uas7.dto.CreateUas7CycleRequest;
import com.example.drmayday.features.uas7.dto.CreateUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.Uas7CycleDetailResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleResponse;
import com.example.drmayday.features.uas7.dto.Uas7DailyScoreResponse;
import com.example.drmayday.features.uas7.dto.Uas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.Uas7ScoreResponse;
import com.example.drmayday.features.uas7.dto.UpdateUas7DailyScoreRequest;
import com.example.drmayday.features.uas7.dto.UpdateUas7CycleStatusRequest;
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

    /**
     * UAS7_SCORE_GET_ELIGIBILITY - Checks for an active MAN medical record and a DANG_THEO_DOI cycle covering today, and reports today's score if present.
     *
     * @return The patient's current UAS7 scoring eligibility
     */
    @GetMapping("/uas7-scores/eligibility")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<Uas7EligibilityResponse>> checkUas7Eligibility() {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.checkEligibility()));
    }

    /**
     * UAS7_SCORE_CREATE_DAILY_SCORE - Saves today's HSS7 and ISS7 scores, resolving or creating a seven-day active cycle when needed.
     *
     * @param req Record identifier, HSS7 and ISS7 scores, optional date, and medication-adherence status
     * @return The newly created daily UAS7 score
     */
    @PostMapping("/uas7-scores")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<Uas7ScoreResponse>> createUas7Score(
            @Valid @RequestBody CreateUas7ScoreRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(uas7Service.createScore(req)));
    }

    /**
     * UAS7_SCORE_UPDATE_DAILY_SCORE - Updates supplied HSS7, ISS7, medication-adherence, or daily-status fields without changing the score date or cycle day.
     *
     * @param uas7ScoreId Identifier of the daily UAS7 score to update
     * @param request Daily score fields to update
     * @return The updated daily UAS7 score
     */
    @PutMapping("/uas7-scores/{uas7_score_id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<Uas7DailyScoreResponse>> updateDailyScore(
            @PathVariable("uas7_score_id") Long uas7ScoreId,
            @Valid @RequestBody UpdateUas7DailyScoreRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.updateDailyScore(uas7ScoreId, request)));
    }

    /**
     * UAS7_SCORE_LIST_PATIENT_SCORES - Returns a patient's UAS7 history with optional date-range and tracking-cycle filters.
     *
     * @param patientId Patient identifier
     * @param fromDate Optional inclusive start date
     * @param toDate Optional inclusive end date
     * @param cycleId Optional tracking-cycle identifier
     * @return The matching daily UAS7 scores, newest first
     */
    @GetMapping("/uas7-scores/patient/{patient_id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<Uas7ScoreResponse>>> getUas7ScoresByPatient(
            @PathVariable("patient_id") String patientId,
            @RequestParam(name = "from_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(name = "to_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(name = "cycle_id", required = false) String cycleId) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.getPatientScores(patientId, fromDate, toDate, cycleId)));
    }

    /**
     * UAS7_SCORE_CREATE_CYCLE - Creates a seven-day DANG_THEO_DOI cycle for a patient when no active cycle overlaps its date range.
     *
     * @param patientId Patient identifier
     * @param req Cycle start date
     * @return The newly created seven-day cycle
     */
    @PostMapping("/patients/{patient_id}/uas7-cycles")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','ADMIN')")
    public ResponseEntity<BaseResponse<Uas7CycleResponse>> createUas7Cycle(
            @PathVariable("patient_id") String patientId,
            @Valid @RequestBody CreateUas7CycleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(uas7Service.createCycle(patientId, req)));
    }

    /**
     * UAS7_SCORE_LIST_CYCLES - Returns a patient's tracking cycles with the count of valid score days for each cycle.
     *
     * @param patientId Patient identifier
     * @return The patient's tracking cycles, newest first
     */
    @GetMapping("/patients/{patient_id}/uas7-cycles")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<Uas7CycleResponse>>> getUas7CyclesByPatient(
            @PathVariable("patient_id") String patientId) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.getPatientCycles(patientId)));
    }

    /**
     * UAS7_SCORE_GET_CYCLE - Returns a tracking cycle and its score logs in date order.
     *
     * @param id Tracking-cycle identifier
     * @return The cycle and its daily score logs
     */
    @GetMapping("/uas7-cycles/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<Uas7CycleDetailResponse>> getUas7CycleDetail(
            @PathVariable("id") String id) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.getCycleDetail(id)));
    }

    /**
     * UAS7_SCORE_UPDATE_CYCLE_STATUS - Changes an active cycle to HOAN_THANH or HUY; terminal cycle statuses cannot be reopened.
     *
     * @param id Tracking-cycle identifier
     * @param req New cycle status
     * @return The updated cycle
     */
    @PutMapping("/uas7-cycles/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','ADMIN')")
    public ResponseEntity<BaseResponse<Uas7CycleResponse>> updateUas7CycleStatus(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateUas7CycleStatusRequest req) {
        return ResponseEntity.ok(BaseResponse.ok(uas7Service.updateCycleStatus(id, req)));
    }
}
