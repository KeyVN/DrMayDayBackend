package com.example.drmayday.features.rbac.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.features.rbac.dto.PermissionUpdateResponse;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.service.PermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PermissionControllerTest {

    private MockMvc mockMvc;
    @Mock
    private PermissionService permissionService;
    @InjectMocks
    private PermissionController permissionController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(permissionController)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }


    @Nested
    @DisplayName("RBAC_LIST_PERMISSIONS")
    class Api_RBAC_LIST_PERMISSIONS_Tests {

        @Test
        @DisplayName("[Alternate Path] Exercises the permissions operation for the valid filters scenario")
        void listPermissions_validFilters_returnsPage() throws Exception {
            when(permissionService.listPermissions("CLINICAL", "record", 1, 10)).thenReturn(
                    new RbacPageResponse<>(List.of(PermissionResponse.builder()
                            .permissionId(8L).permissionName("read_records").permissionGroup("CLINICAL").build()),
                            1, 10, 1, 1));
            mockMvc.perform(get("/api/v1/permissions")
                            .param("permission_group", "CLINICAL")
                            .param("keyword", "record")
                            .param("page", "1")
                            .param("page_size", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items[0].permission_id").value(8))
                    .andExpect(jsonPath("$.data.items[0].permission_group").value("CLINICAL"));
        }
    }

    @Nested
    @DisplayName("RBAC_GET_PERMISSION_DETAIL")
    class Api_RBAC_GET_PERMISSION_DETAIL_Tests {

        @Test
        @DisplayName("[Unhappy Path] Exercises the permission detail operation for the missing permission scenario")
        void getPermissionDetail_missingPermission_returnsNotFound() throws Exception {
            when(permissionService.getPermissionDetail(99L)).thenThrow(new AppException(ErrorCode.PERMISSION_NOT_FOUND));
            mockMvc.perform(get("/api/v1/permissions/99"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3017"));
        }
    }

    @Nested
    @DisplayName("RBAC_UPDATE_PERMISSION")
    class Api_RBAC_UPDATE_PERMISSION_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the permission operation for valid metadata")
        void updatePermission_validMetadata_returnsUpdatedPermission() throws Exception {
            when(permissionService.updatePermission(eq(8L), any())).thenReturn(
                    new PermissionUpdateResponse(8L, "read_records", "ADMIN", "Updated", null));
            mockMvc.perform(put("/api/v1/permissions/8").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"permission_group\":\"ADMIN\",\"description\":\"Updated\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.permission_name").value("read_records"))
                    .andExpect(jsonPath("$.data.permission_group").value("ADMIN"))
                    .andExpect(jsonPath("$.data.created_at").doesNotExist());
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the permission operation for a permission-name mutation")
        void updatePermission_nameMutation_returnsBadRequest() throws Exception {
            when(permissionService.updatePermission(eq(8L), any()))
                    .thenThrow(new AppException(ErrorCode.INVALID_PARAMETER_VALUE));
            mockMvc.perform(put("/api/v1/permissions/8").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"permission_name\":\"renamed\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));
        }
    }

}
