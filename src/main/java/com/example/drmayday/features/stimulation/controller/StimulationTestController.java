package com.example.drmayday.features.stimulation.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.stimulation.dto.CreateStimulationTestResultsRequest;
import com.example.drmayday.features.stimulation.dto.StimulationTestResultResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionDetailResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionResponse;
import com.example.drmayday.features.stimulation.dto.UpsertStimulationTestSessionRequest;
import com.example.drmayday.features.stimulation.dto.UpdateStimulationTestResultRequest;
import com.example.drmayday.features.stimulation.service.StimulationTestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class StimulationTestController {

    private final StimulationTestService stimulationTestService;

    /** STIM_TEST_SESSION_UPSERT - Saves medication-discontinuation details for a chronic exam. */
    @PutMapping("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session")
    @PreAuthorize("hasAnyRole('ADMIN','BAC_SI','DOCTOR','DIEU_DUONG','NURSE')")
    public ResponseEntity<BaseResponse<StimulationTestSessionResponse>> upsertStimulationTestSession(
            @PathVariable("record_id") Long recordId,
            @PathVariable("exam_id") Long examId,
            @Valid @RequestBody(required = false) UpsertStimulationTestSessionRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Saved successfully",
                stimulationTestService.upsertSession(recordId, examId, request)));
    }

    /** STIM_TEST_SESSION_GET - Returns discontinuation details and result items for a chronic exam. */
    @GetMapping("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<StimulationTestSessionDetailResponse>> getStimulationTestSession(
            @PathVariable("record_id") Long recordId,
            @PathVariable("exam_id") Long examId) {
        return ResponseEntity.ok(BaseResponse.ok(
                stimulationTestService.getSessionDetail(recordId, examId)));
    }

    /** STIM_TEST_RESULTS_BULK_CREATE - Creates result items for a chronic exam's stimulation session. */
    @PostMapping("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session/results")
    @PreAuthorize("hasAnyRole('ADMIN','BAC_SI','DOCTOR','DIEU_DUONG','NURSE')")
    public ResponseEntity<BaseResponse<List<StimulationTestResultResponse>>> createStimulationTestResults(
            @PathVariable("record_id") Long recordId,
            @PathVariable("exam_id") Long examId,
            @Valid @RequestBody(required = false) CreateStimulationTestResultsRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully",
                        stimulationTestService.createResultsBulk(recordId, examId, request)));
    }

    /** STIM_TEST_RESULT_UPDATE - Updates supplied fields on one result item. */
    @PutMapping("/api/v1/stimulation-test-results/{stimulation_test_result_id}")
    @PreAuthorize("hasAnyRole('ADMIN','BAC_SI','DOCTOR','DIEU_DUONG','NURSE')")
    public ResponseEntity<BaseResponse<StimulationTestResultResponse>> updateStimulationTestResult(
            @PathVariable("stimulation_test_result_id") Long resultId,
            @Valid @RequestBody(required = false) UpdateStimulationTestResultRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Updated successfully",
                stimulationTestService.updateResult(resultId, request)));
    }

    /** STIM_TEST_RESULT_DELETE - Deletes one result item. */
    @DeleteMapping("/api/v1/stimulation-test-results/{stimulation_test_result_id}")
    @PreAuthorize("hasAnyRole('ADMIN','BAC_SI','DOCTOR','DIEU_DUONG','NURSE')")
    public ResponseEntity<BaseResponse<Void>> deleteStimulationTestResult(
            @PathVariable("stimulation_test_result_id") Long resultId) {
        stimulationTestService.deleteResult(resultId);
        return ResponseEntity.ok(BaseResponse.success("Deleted successfully", null));
    }
}
