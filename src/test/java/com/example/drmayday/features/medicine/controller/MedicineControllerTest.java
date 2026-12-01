package com.example.drmayday.features.medicine.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.medicine.dto.CreateMedicineRequest;
import com.example.drmayday.features.medicine.dto.MedicineResponse;
import com.example.drmayday.features.medicine.dto.UpdateMedicineRequest;
import com.example.drmayday.features.medicine.service.MedicineService;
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

import java.time.OffsetDateTime;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MedicineControllerTest {

    private MockMvc mockMvc;

    @Mock
    private MedicineService medicineService;

    @InjectMocks
    private MedicineController medicineController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(medicineController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("MEDICINE_CREATE")
    class CreateMedicineTests {

        @Test
        @DisplayName("[Happy Path] POST creates a medicine using the API field names")
        void createMedicine_validRequest_returnsCreatedMedicine() throws Exception {
            when(medicineService.createMedicine(any(CreateMedicineRequest.class)))
                    .thenReturn(medicine("MED-1", "Cetirizine", "Cetirizine", "Khang histamine H1 TH2"));

            mockMvc.perform(post("/api/v1/medicines")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"medicine_id":"MED-1","medicine_name":"Cetirizine",
                                     "active_ingredient":"Cetirizine","treatment_group":"Khang histamine H1 TH2"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.medicine_id").value("MED-1"))
                    .andExpect(jsonPath("$.data.medicine_name").value("Cetirizine"))
                    .andExpect(jsonPath("$.data.active_ingredient").value("Cetirizine"))
                    .andExpect(jsonPath("$.data.treatment_group").value("Khang histamine H1 TH2"))
                    .andExpect(jsonPath("$.data.created_at").exists())
                    .andExpect(jsonPath("$.data.ma_thuoc").doesNotExist());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate medicine_id returns HTTP 409")
        void createMedicine_duplicateId_returnsConflict() throws Exception {
            when(medicineService.createMedicine(any(CreateMedicineRequest.class)))
                    .thenThrow(new AppException(ErrorCode.RESOURCE_CONFLICT, "Medicine ID already exists"));

            mockMvc.perform(post("/api/v1/medicines")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"medicine_id\":\"MED-1\",\"medicine_name\":\"Cetirizine\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("409"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing body returns required-parameter error")
        void createMedicine_missingBody_returnsBadRequest() throws Exception {
            when(medicineService.createMedicine(isNull()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(post("/api/v1/medicines"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("MEDICINE_LIST")
    class ListMedicinesTests {

        @Test
        @DisplayName("[Happy Path] GET returns an empty catalog")
        void getMedicines_emptyCatalog_returnsEmptyArray() throws Exception {
            when(medicineService.getMedicines(null)).thenReturn(List.of());

            mockMvc.perform(get("/api/v1/medicines"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(0));
        }

        @Test
        @DisplayName("[Alternate Path] treatment_group filters the catalog")
        void getMedicines_groupFilter_returnsMatchingMedicines() throws Exception {
            when(medicineService.getMedicines("Khac"))
                    .thenReturn(List.of(medicine("MED-2", "Other medicine", null, "Khac")));

            mockMvc.perform(get("/api/v1/medicines").param("treatment_group", "Khac"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].medicine_id").value("MED-2"))
                    .andExpect(jsonPath("$.data[0].active_ingredient").value(nullValue()))
                    .andExpect(jsonPath("$.data[0].treatment_group").value("Khac"));

            verify(medicineService).getMedicines("Khac");
        }

        @Test
        @DisplayName("[Unhappy Path] Unsupported treatment_group returns invalid-value error")
        void getMedicines_invalidGroup_returnsBadRequest() throws Exception {
            when(medicineService.getMedicines("Unknown"))
                    .thenThrow(new AppException(ErrorCode.INVALID_PARAMETER_VALUE));

            mockMvc.perform(get("/api/v1/medicines").param("treatment_group", "Unknown"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }
    }

    @Nested
    @DisplayName("MEDICINE_GET")
    class GetMedicineTests {

        @Test
        @DisplayName("[Happy Path] GET by medicine_id returns the matching medicine")
        void getMedicine_existingId_returnsMedicine() throws Exception {
            when(medicineService.getMedicine("MED-1"))
                    .thenReturn(medicine("MED-1", "Cetirizine", null, null));

            mockMvc.perform(get("/api/v1/medicines/MED-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.medicine_id").value("MED-1"))
                    .andExpect(jsonPath("$.data.medicine_name").value("Cetirizine"));
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown medicine_id returns resource-not-found error")
        void getMedicine_unknownId_returnsNotFound() throws Exception {
            when(medicineService.getMedicine("missing"))
                    .thenThrow(new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Medicine not found"));

            mockMvc.perform(get("/api/v1/medicines/missing"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("2006"));
        }
    }

    @Nested
    @DisplayName("MEDICINE_UPDATE")
    class UpdateMedicineTests {

        @Test
        @DisplayName("[Happy Path] PUT updates medicine details and returns the API response shape")
        void updateMedicine_validRequest_returnsUpdatedMedicine() throws Exception {
            when(medicineService.updateMedicine(eq("MED-1"), any(UpdateMedicineRequest.class)))
                    .thenReturn(medicine("MED-1", "Cetirizine 10 mg", "Cetirizine", "Khang histamine H1 TH2"));

            mockMvc.perform(put("/api/v1/medicines/MED-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"medicine_name":"Cetirizine 10 mg","active_ingredient":"Cetirizine",
                                     "treatment_group":"Khang histamine H1 TH2"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.medicine_id").value("MED-1"))
                    .andExpect(jsonPath("$.data.medicine_name").value("Cetirizine 10 mg"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing body returns required-parameter error")
        void updateMedicine_missingBody_returnsBadRequest() throws Exception {
            when(medicineService.updateMedicine(eq("MED-1"), isNull()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(put("/api/v1/medicines/MED-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("MEDICINE_DELETE")
    class DeleteMedicineTests {

        @Test
        @DisplayName("[Happy Path] DELETE removes an unreferenced medicine")
        void deleteMedicine_unusedId_returnsSuccess() throws Exception {
            doNothing().when(medicineService).deleteMedicine("MED-1");

            mockMvc.perform(delete("/api/v1/medicines/MED-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }

        @Test
        @DisplayName("[Unhappy Path] DELETE returns conflict when a prescription references the medicine")
        void deleteMedicine_referencedId_returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.RESOURCE_CONFLICT, "Medicine is referenced by a prescription"))
                    .when(medicineService).deleteMedicine("MED-1");

            mockMvc.perform(delete("/api/v1/medicines/MED-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("409"));
        }
    }

    private MedicineResponse medicine(String id, String name, String ingredient, String group) {
        OffsetDateTime timestamp = OffsetDateTime.parse("2025-01-01T10:00:00Z");
        return MedicineResponse.builder()
                .medicineId(id)
                .medicineName(name)
                .activeIngredient(ingredient)
                .treatmentGroup(group)
                .createdAt(timestamp)
                .updatedAt(timestamp)
                .build();
    }
}
