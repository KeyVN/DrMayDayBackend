package com.example.drmayday.features.stimulation.service;

import com.example.drmayday.features.stimulation.dto.CreateStimulationTestResultsRequest;
import com.example.drmayday.features.stimulation.dto.StimulationTestResultResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionDetailResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionResponse;
import com.example.drmayday.features.stimulation.dto.UpsertStimulationTestSessionRequest;
import com.example.drmayday.features.stimulation.dto.UpdateStimulationTestResultRequest;

import java.util.List;

public interface StimulationTestService {

    /** STIM_TEST_SESSION_UPSERT - Creates or updates discontinuation details for a chronic exam. */
    StimulationTestSessionResponse upsertSession(Long recordId, Long examId,
                                                  UpsertStimulationTestSessionRequest request);

    /** STIM_TEST_SESSION_GET - Returns session details and result items for a chronic exam. */
    StimulationTestSessionDetailResponse getSessionDetail(Long recordId, Long examId);

    /** STIM_TEST_RESULTS_BULK_CREATE - Creates all submitted results under an existing stimulation session. */
    List<StimulationTestResultResponse> createResultsBulk(Long recordId, Long examId,
                                                          CreateStimulationTestResultsRequest request);

    /** STIM_TEST_RESULT_UPDATE - Updates the supplied fields of one result item. */
    StimulationTestResultResponse updateResult(Long resultId, UpdateStimulationTestResultRequest request);

    /** STIM_TEST_RESULT_DELETE - Deletes one result item. */
    void deleteResult(Long resultId);
}
