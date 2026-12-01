package com.example.drmayday.features.uas7.service;

import com.example.drmayday.features.uas7.dto.CreateUas7CycleRequest;
import com.example.drmayday.features.uas7.dto.CreateUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.Uas7CycleDetailResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleResponse;
import com.example.drmayday.features.uas7.dto.Uas7DailyScoreResponse;
import com.example.drmayday.features.uas7.dto.Uas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.Uas7ScoreResponse;
import com.example.drmayday.features.uas7.dto.UpdateUas7DailyScoreRequest;
import com.example.drmayday.features.uas7.dto.UpdateUas7CycleStatusRequest;

import java.time.LocalDate;
import java.util.List;

public interface Uas7Service {

    /** UAS7_SCORE_GET_ELIGIBILITY - Checks for an active MAN medical record and a DANG_THEO_DOI cycle covering today, and reports today's score if present. */
    Uas7EligibilityResponse checkEligibility();

    /** UAS7_SCORE_CREATE_DAILY_SCORE - Saves today's HSS7 and ISS7 scores, resolving or creating a seven-day active cycle when needed. */
    Uas7ScoreResponse createScore(CreateUas7ScoreRequest request);

    /** UAS7_SCORE_UPDATE_DAILY_SCORE - Updates supplied HSS7, ISS7, medication-adherence, or daily-status fields without changing the score date or cycle day. */
    Uas7DailyScoreResponse updateDailyScore(Long uas7ScoreId, UpdateUas7DailyScoreRequest request);

    /** UAS7_SCORE_LIST_PATIENT_SCORES - Returns a patient's UAS7 history with optional date-range and tracking-cycle filters. */
    List<Uas7ScoreResponse> getPatientScores(String patientId, LocalDate fromDate, LocalDate toDate, String cycleId);

    /** UAS7_SCORE_CREATE_CYCLE - Creates a seven-day DANG_THEO_DOI cycle for a patient when no active cycle overlaps its date range. */
    Uas7CycleResponse createCycle(String patientId, CreateUas7CycleRequest request);

    /** UAS7_SCORE_LIST_CYCLES - Returns a patient's tracking cycles with the count of valid score days for each cycle. */
    List<Uas7CycleResponse> getPatientCycles(String patientId);

    /** UAS7_SCORE_GET_CYCLE - Returns a tracking cycle and its score logs in date order. */
    Uas7CycleDetailResponse getCycleDetail(String cycleId);

    /** UAS7_SCORE_UPDATE_CYCLE_STATUS - Changes an active cycle to HOAN_THANH or HUY; terminal cycle statuses cannot be reopened. */
    Uas7CycleResponse updateCycleStatus(String cycleId, UpdateUas7CycleStatusRequest request);
}
