package com.example.drmayday.features.testtype.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.testtype.dto.CreateTestTypeRequest;
import com.example.drmayday.features.testtype.dto.TestTypeResponse;
import com.example.drmayday.features.testtype.dto.UpdateTestTypeRequest;
import com.example.drmayday.features.testtype.service.TestTypeService;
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

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TestTypeControllerTest {

    private MockMvc mockMvc;

    @Mock
    private TestTypeService testTypeService;

    @InjectMocks
    private TestTypeController testTypeController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(testTypeController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("TEST_TYPE_CREATE")
    class CreateTestTypeTests {

        @Test
        @DisplayName("[Happy Path] POST returns the created test type using the API field names")
        void createTestType_validRequest_returnsCreatedResponse() throws Exception {
            when(testTypeService.createTestType(any(CreateTestTypeRequest.class)))
                    .thenReturn(testType(10L, "Pressure test", "Weight suspension", "15.50"));

            mockMvc.perform(post("/api/v1/test-types")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"test_type_name":"Pressure test","procedure_method":"Weight suspension",
                                     "standard_duration":15.5}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.test_type_id").value(10))
                    .andExpect(jsonPath("$.data.test_type_name").value("Pressure test"))
                    .andExpect(jsonPath("$.data.procedure_method").value("Weight suspension"))
                    .andExpect(jsonPath("$.data.standard_duration").value(15.5))
                    .andExpect(jsonPath("$.data.ma_nghiem_phap").doesNotExist());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate name returns conflict code 3023")
        void createTestType_duplicateName_returnsConflict() throws Exception {
            when(testTypeService.createTestType(any(CreateTestTypeRequest.class)))
                    .thenThrow(new AppException(ErrorCode.TEST_TYPE_ALREADY_EXISTS));

            mockMvc.perform(post("/api/v1/test-types")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"test_type_name\":\"Pressure test\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("3023"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing body returns required-parameter error")
        void createTestType_missingBody_returnsBadRequest() throws Exception {
            when(testTypeService.createTestType(isNull()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(post("/api/v1/test-types"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Non-numeric standard_duration returns invalid-type error")
        void createTestType_nonNumericDuration_returnsBadRequest() throws Exception {
            mockMvc.perform(post("/api/v1/test-types")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"test_type_name\":\"Pressure test\",\"standard_duration\":\"fast\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_LIST")
    class ListTestTypesTests {

        @Test
        @DisplayName("[Happy Path] GET returns an empty array when the catalog is empty")
        void getTestTypes_emptyCatalog_returnsEmptyArray() throws Exception {
            when(testTypeService.getTestTypes()).thenReturn(List.of());

            mockMvc.perform(get("/api/v1/test-types"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(0));
        }

        @Test
        @DisplayName("[Alternate Path] GET returns catalog entries with decimal duration")
        void getTestTypes_catalogHasEntries_returnsTestTypes() throws Exception {
            when(testTypeService.getTestTypes())
                    .thenReturn(List.of(testType(1L, "Skin writing", null, "0.75")));

            mockMvc.perform(get("/api/v1/test-types"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].test_type_id").value(1))
                    .andExpect(jsonPath("$.data[0].test_type_name").value("Skin writing"))
                    .andExpect(jsonPath("$.data[0].standard_duration").value(0.75));
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_GET")
    class GetTestTypeTests {

        @Test
        @DisplayName("[Happy Path] GET by test_type_id returns the matching test type")
        void getTestType_existingId_returnsTestType() throws Exception {
            when(testTypeService.getTestType(1L))
                    .thenReturn(testType(1L, "Skin writing", null, null));

            mockMvc.perform(get("/api/v1/test-types/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.test_type_id").value(1))
                    .andExpect(jsonPath("$.data.test_type_name").value("Skin writing"));
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns test-type not-found code")
        void getTestType_unknownId_returnsNotFound() throws Exception {
            when(testTypeService.getTestType(999L))
                    .thenThrow(new AppException(ErrorCode.TEST_TYPE_NOT_FOUND));

            mockMvc.perform(get("/api/v1/test-types/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("8301"));
        }

        @Test
        @DisplayName("[Unhappy Path] Non-numeric ID returns invalid-type code")
        void getTestType_nonNumericId_returnsBadRequest() throws Exception {
            mockMvc.perform(get("/api/v1/test-types/not-a-number"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_UPDATE")
    class UpdateTestTypeTests {

        @Test
        @DisplayName("[Happy Path] PUT updates the test type and returns the API response shape")
        void updateTestType_validRequest_returnsUpdatedTestType() throws Exception {
            when(testTypeService.updateTestType(eq(1L), any(UpdateTestTypeRequest.class)))
                    .thenReturn(testType(1L, "Skin writing v2", "Fric test", "10.25"));

            mockMvc.perform(put("/api/v1/test-types/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"test_type_name":"Skin writing v2","procedure_method":"Fric test",
                                     "standard_duration":10.25}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.test_type_name").value("Skin writing v2"))
                    .andExpect(jsonPath("$.data.standard_duration").value(10.25));
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate name returns conflict code 3023")
        void updateTestType_duplicateName_returnsConflict() throws Exception {
            when(testTypeService.updateTestType(eq(1L), any(UpdateTestTypeRequest.class)))
                    .thenThrow(new AppException(ErrorCode.TEST_TYPE_ALREADY_EXISTS));

            mockMvc.perform(put("/api/v1/test-types/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"test_type_name\":\"Existing test\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("3023"));
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_DELETE")
    class DeleteTestTypeTests {

        @Test
        @DisplayName("[Happy Path] DELETE removes the test type and returns success")
        void deleteTestType_unusedId_returnsSuccess() throws Exception {
            doNothing().when(testTypeService).deleteTestType(10L);

            mockMvc.perform(delete("/api/v1/test-types/10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }

        @Test
        @DisplayName("[Unhappy Path] DELETE rejects a test type referenced by results")
        void deleteTestType_referencedId_returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.TEST_TYPE_IN_USE))
                    .when(testTypeService).deleteTestType(1L);

            mockMvc.perform(delete("/api/v1/test-types/1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("8303"));
        }
    }

    private TestTypeResponse testType(Long id, String name, String method, String duration) {
        return TestTypeResponse.builder()
                .testTypeId(id)
                .testTypeName(name)
                .procedureMethod(method)
                .standardDuration(duration == null ? null : new BigDecimal(duration))
                .build();
    }
}
