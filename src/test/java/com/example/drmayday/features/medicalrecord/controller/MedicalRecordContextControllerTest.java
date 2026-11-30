package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordContextService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MedicalRecordContextControllerTest {

    private MockMvc mockMvc;
    @Mock private MedicalRecordContextService contextService;
    @InjectMocks private MedicalRecordContextController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_UPSERT_ALLERGY_CONTEXT")
    class AllergyContextTests {
        @Test
        @DisplayName("[Happy Path] Valid allergy context is persisted")
        void upsertAllergyContext_validRequest_returnsContext() throws Exception {
            when(contextService.upsertAllergyContext(any())).thenReturn(
                    AllergyContextResponse.builder().recordId(4L).allergyContextId(5L).build());

            mockMvc.perform(put("/api/v1/allergy-context")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\":4,\"suspected_food\":\"peanut\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.record_id").value(4))
                    .andExpect(jsonPath("$.data.allergy_context_id").value(5));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_UPSERT_PREVIOUS_EPISODES")
    class PreviousEpisodesTests {
        @Test
        @DisplayName("[Happy Path] Valid previous episode history is persisted")
        void upsertPreviousEpisodes_validRequest_returnsHistory() throws Exception {
            when(contextService.upsertPreviousEpisodes(any())).thenReturn(
                    PreviousEpisodesResponse.builder().recordId(4L).previousEpisodeHistoryId(6L).build());

            mockMvc.perform(put("/api/v1/previous-episodes")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\":4,\"previous_episode_count\":2}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.record_id").value(4))
                    .andExpect(jsonPath("$.data.previous_episode_history_id").value(6));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_UPSERT_INFECTION_STATUS")
    class InfectionStatusTests {
        @Test
        @DisplayName("[Happy Path] Valid infection status is persisted")
        void upsertInfectionStatus_validRequest_returnsStatus() throws Exception {
            when(contextService.upsertInfectionStatus(any())).thenReturn(
                    InfectionStatusResponse.builder().recordId(4L).infectionStatusId(7L).build());

            mockMvc.perform(put("/api/v1/infection-status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\":4,\"cough\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.record_id").value(4))
                    .andExpect(jsonPath("$.data.infection_status_id").value(7));
        }
    }
}
