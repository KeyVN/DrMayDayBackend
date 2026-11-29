package com.example.drmayday.features.rbac.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.rbac.dto.CreateRoleRequest;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.dto.RoleDetailResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionSummaryResponse;
import com.example.drmayday.features.rbac.dto.RoleResponse;
import com.example.drmayday.features.rbac.dto.RoleUpdateResponse;
import com.example.drmayday.features.rbac.service.RoleService;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RoleControllerTest {

    private MockMvc mockMvc;
    @Mock
    private RoleService roleService;
    @InjectMocks
    private RoleController roleController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(roleController)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    @DisplayName("RBAC_CREATE_ROLE [Happy Path] POST creates role")
    void createRole_validRequest_returnsCreated() throws Exception {
        when(roleService.createRole(any(CreateRoleRequest.class))).thenReturn(
                RoleResponse.builder().roleId(5L).roleName("nurse").displayName("Nurse").build());
        mockMvc.perform(post("/api/v1/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role_name\":\"nurse\",\"display_name\":\"Nurse\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1001"))
                .andExpect(jsonPath("$.data.role_id").value(5));
    }

    @Test
    @DisplayName("RBAC_CREATE_ROLE [Unhappy Path] Missing display_name returns 2001")
    void createRole_missingRequiredField_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role_name\":\"nurse\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2001"));
    }

    @Test
    @DisplayName("RBAC_LIST_ROLES [Happy Path] Returns paginated roles")
    void listRoles_pageRequested_returnsPage() throws Exception {
        when(roleService.listRoles("doc", 2, 5)).thenReturn(
                new RbacPageResponse<>(List.of(RoleResponse.builder().roleId(1L).roleName("doctor").build()),
                        2, 5, 6, 2));
        mockMvc.perform(get("/api/v1/roles").param("keyword", "doc").param("page", "2").param("page_size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].role_name").value("doctor"))
                .andExpect(jsonPath("$.data.page").value(2));
    }

    @Test
    @DisplayName("RBAC_GET_ROLE_DETAIL [Happy Path] Returns role detail")
    void getRoleDetail_existingRole_returnsDetail() throws Exception {
        when(roleService.getRoleDetail(1L)).thenReturn(
                new RoleDetailResponse(1L, "doctor", "Doctor", null, null, null,
                        List.of(new RolePermissionSummaryResponse(3L, "read_records", "CLINICAL", "Read records"))));
        mockMvc.perform(get("/api/v1/roles/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role_id").value(1))
                .andExpect(jsonPath("$.data.permissions[0].permission_id").value(3))
                .andExpect(jsonPath("$.data.permissions[0].created_at").doesNotExist());
    }

    @Test
    @DisplayName("RBAC_UPDATE_ROLE [Happy Path] Updates role")
    void updateRole_validPatch_returnsUpdatedRole() throws Exception {
        when(roleService.updateRole(eq(1L), any())).thenReturn(
                new RoleUpdateResponse(1L, "doctor", "Senior doctor", null, null));
        mockMvc.perform(put("/api/v1/roles/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"display_name\":\"Senior doctor\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.display_name").value("Senior doctor"))
                .andExpect(jsonPath("$.data.created_at").doesNotExist());
    }

    @Test
    @DisplayName("RBAC_DELETE_ROLE [Exception Path] Role in use returns 3109")
    void deleteRole_inUse_returnsConflict() throws Exception {
        org.mockito.Mockito.doThrow(new AppException(ErrorCode.ROLE_IN_USE))
                .when(roleService).deleteRole(1L);
        mockMvc.perform(delete("/api/v1/roles/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("3109"));
        verify(roleService).deleteRole(1L);
    }
}
