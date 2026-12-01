package com.example.drmayday.features.whealcharacteristic.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.whealcharacteristic.dto.CreateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.UpdateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.WhealCharacteristicResponse;
import com.example.drmayday.features.whealcharacteristic.service.WhealCharacteristicService;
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
class WhealCharacteristicControllerTest {

    private MockMvc mockMvc;

    @Mock
    private WhealCharacteristicService whealCharacteristicService;

    @InjectMocks
    private WhealCharacteristicController whealCharacteristicController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(whealCharacteristicController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("WHEAL_CREATE")
    class CreateWhealCharacteristicTests {

        @Test
        @DisplayName("[Happy Path] POST creates a characteristic with the documented response fields")
        void createWhealCharacteristic_validRequest_returnsCreatedCharacteristic() throws Exception {
            when(whealCharacteristicService.createWhealCharacteristic(any(CreateWhealCharacteristicRequest.class)))
                    .thenReturn(characteristic(10L, "Raised wheal", "Raised and pale"));

            mockMvc.perform(post("/api/v1/wheal-characteristics")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"characteristic_name":"Raised wheal","description":"Raised and pale"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.message").value("Created successfully"))
                    .andExpect(jsonPath("$.data.wheal_characteristic_id").value(10))
                    .andExpect(jsonPath("$.data.characteristic_name").value("Raised wheal"))
                    .andExpect(jsonPath("$.data.description").value("Raised and pale"))
                    .andExpect(jsonPath("$.data.ma_dac_diem_san_phu").doesNotExist());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate normalized name returns HTTP 409")
        void createWhealCharacteristic_duplicateName_returnsConflict() throws Exception {
            when(whealCharacteristicService.createWhealCharacteristic(any(CreateWhealCharacteristicRequest.class)))
                    .thenThrow(new AppException(ErrorCode.RESOURCE_CONFLICT, "Characteristic name already exists"));

            mockMvc.perform(post("/api/v1/wheal-characteristics")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"characteristic_name\":\"Raised wheal\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("409"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing body returns required-parameter error")
        void createWhealCharacteristic_missingBody_returnsBadRequest() throws Exception {
            when(whealCharacteristicService.createWhealCharacteristic(isNull()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(post("/api/v1/wheal-characteristics"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("WHEAL_LIST")
    class ListWhealCharacteristicsTests {

        @Test
        @DisplayName("[Happy Path] GET returns the available characteristics")
        void getWhealCharacteristics_catalogHasEntries_returnsCharacteristics() throws Exception {
            when(whealCharacteristicService.getWhealCharacteristics())
                    .thenReturn(List.of(characteristic(1L, "Raised wheal", "Raised"),
                            characteristic(2L, "Pale center", null)));

            mockMvc.perform(get("/api/v1/wheal-characteristics"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.length()").value(2))
                    .andExpect(jsonPath("$.data[0].wheal_characteristic_id").value(1))
                    .andExpect(jsonPath("$.data[0].characteristic_name").value("Raised wheal"))
                    .andExpect(jsonPath("$.data[1].description").value(nullValue()));
        }

        @Test
        @DisplayName("[Alternate Path] Empty catalog returns an empty array")
        void getWhealCharacteristics_emptyCatalog_returnsEmptyArray() throws Exception {
            when(whealCharacteristicService.getWhealCharacteristics()).thenReturn(List.of());

            mockMvc.perform(get("/api/v1/wheal-characteristics"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(0));
        }
    }

    @Nested
    @DisplayName("WHEAL_UPDATE")
    class UpdateWhealCharacteristicTests {

        @Test
        @DisplayName("[Happy Path] PUT updates name and description")
        void updateWhealCharacteristic_validRequest_returnsUpdatedCharacteristic() throws Exception {
            when(whealCharacteristicService.updateWhealCharacteristic(eq(10L),
                    any(UpdateWhealCharacteristicRequest.class)))
                    .thenReturn(characteristic(10L, "Updated wheal", "Updated description"));

            mockMvc.perform(put("/api/v1/wheal-characteristics/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"characteristic_name":"Updated wheal",
                                     "description":"Updated description"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Updated successfully"))
                    .andExpect(jsonPath("$.data.wheal_characteristic_id").value(10))
                    .andExpect(jsonPath("$.data.characteristic_name").value("Updated wheal"));
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns resource-not-found error")
        void updateWhealCharacteristic_unknownId_returnsNotFound() throws Exception {
            when(whealCharacteristicService.updateWhealCharacteristic(eq(999L),
                    any(UpdateWhealCharacteristicRequest.class)))
                    .thenThrow(new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Characteristic not found"));

            mockMvc.perform(put("/api/v1/wheal-characteristics/999")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"characteristic_name\":\"Updated\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("2006"));
        }

        @Test
        @DisplayName("[Unhappy Path] Non-numeric ID returns invalid-type error")
        void updateWhealCharacteristic_nonNumericId_returnsBadRequest() throws Exception {
            mockMvc.perform(put("/api/v1/wheal-characteristics/abc")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"characteristic_name\":\"Updated\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate name returns HTTP 409")
        void updateWhealCharacteristic_duplicateName_returnsConflict() throws Exception {
            when(whealCharacteristicService.updateWhealCharacteristic(eq(10L),
                    any(UpdateWhealCharacteristicRequest.class)))
                    .thenThrow(new AppException(ErrorCode.RESOURCE_CONFLICT, "Characteristic name already exists"));

            mockMvc.perform(put("/api/v1/wheal-characteristics/10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"characteristic_name\":\"Existing\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("409"));
        }
    }

    @Nested
    @DisplayName("WHEAL_DELETE")
    class DeleteWhealCharacteristicTests {

        @Test
        @DisplayName("[Happy Path] DELETE removes an unreferenced characteristic")
        void deleteWhealCharacteristic_unusedId_returnsSuccess() throws Exception {
            doNothing().when(whealCharacteristicService).deleteWhealCharacteristic(10L);

            mockMvc.perform(delete("/api/v1/wheal-characteristics/10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Deleted successfully"));

            verify(whealCharacteristicService).deleteWhealCharacteristic(10L);
        }

        @Test
        @DisplayName("[Unhappy Path] Referenced characteristic returns conflict")
        void deleteWhealCharacteristic_referencedId_returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.RESOURCE_CONFLICT, "Characteristic is in use"))
                    .when(whealCharacteristicService).deleteWhealCharacteristic(10L);

            mockMvc.perform(delete("/api/v1/wheal-characteristics/10"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("409"));
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns resource-not-found error")
        void deleteWhealCharacteristic_unknownId_returnsNotFound() throws Exception {
            doThrow(new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Characteristic not found"))
                    .when(whealCharacteristicService).deleteWhealCharacteristic(999L);

            mockMvc.perform(delete("/api/v1/wheal-characteristics/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("2006"));
        }

        @Test
        @DisplayName("[Unhappy Path] Non-numeric ID returns invalid-type error")
        void deleteWhealCharacteristic_nonNumericId_returnsBadRequest() throws Exception {
            mockMvc.perform(delete("/api/v1/wheal-characteristics/abc"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }
    }

    private WhealCharacteristicResponse characteristic(Long id, String name, String description) {
        return WhealCharacteristicResponse.builder()
                .whealCharacteristicId(id)
                .characteristicName(name)
                .description(description)
                .build();
    }
}
