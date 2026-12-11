package com.example.drmayday.features.rbac.controller;

import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.rbac.dto.AssignedRolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionItemResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;
import com.example.drmayday.features.rbac.service.RolePermissionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RolePermissionControllerTest {

    private MockMvc mockMvc;
    @Mock
    private RolePermissionService rolePermissionService;
    @InjectMocks
    private RolePermissionController rolePermissionController;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.create(1L, 42L, "0900000001", "admin");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        mockMvc = MockMvcBuilders.standaloneSetup(rolePermissionController)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }


    @Nested
    @DisplayName("RBAC_ASSIGN_ROLE_PERMISSIONS")
    class Api_RBAC_ASSIGN_ROLE_PERMISSIONS_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the role permissions operation for a valid request")
        void setRolePermissions_validRequest_returnsAssignment() throws Exception {
            OffsetDateTime assignedAt = OffsetDateTime.now();
            when(rolePermissionService.setRolePermissions(eq(1L), any(), eq(42L)))
                    .thenReturn(new AssignedRolePermissionsResponse(1L, List.of(3L, 4L), assignedAt));
            mockMvc.perform(put("/api/v1/roles/1/permissions")
                            .contentType("application/json")
                            .content("{\"permission_ids\":[3,4]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.role_id").value(1))
                    .andExpect(jsonPath("$.data.permission_ids[0]").value(3))
                    .andExpect(jsonPath("$.data.assigned_at").exists());
            verify(rolePermissionService).setRolePermissions(eq(1L), any(), eq(42L));
        }
    }

    @Nested
    @DisplayName("RBAC_LIST_ROLE_PERMISSIONS")
    class Api_RBAC_LIST_ROLE_PERMISSIONS_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the role permissions operation for an existing role")
        void getRolePermissions_existingRole_returnsAssignments() throws Exception {
            when(rolePermissionService.getRolePermissions(1L)).thenReturn(new RolePermissionsResponse(1L, List.of(
                    new RolePermissionItemResponse(3L, "read_records", "CLINICAL", "Read records",
                            OffsetDateTime.now(), 42L))));
            mockMvc.perform(get("/api/v1/roles/1/permissions"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.role_id").value(1))
                    .andExpect(jsonPath("$.data.permissions[0].assigned_by_person_id").value(42));
        }
    }

    @Nested
    @DisplayName("RBAC_REMOVE_ROLE_PERMISSION")
    class Api_RBAC_REMOVE_ROLE_PERMISSION_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the role permission operation for an existing assignment")
        void deleteRolePermission_existingRelation_returnsSuccess() throws Exception {
            mockMvc.perform(delete("/api/v1/roles/1/permissions/3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
            verify(rolePermissionService).deleteRolePermission(1L, 3L);
        }
    }

    @Nested
    @DisplayName("RBAC_SECURITY_ANNOTATIONS")
    class SecurityAnnotationsTests {

        @Test
        @DisplayName("[Happy Path] Yêu cầu quyền ADMIN cho toàn bộ endpoint quản lý quyền của vai trò")
        void allEndpoints_requireAdminRole() throws NoSuchMethodException {
            PreAuthorize setAuth = RolePermissionController.class
                    .getMethod("setRolePermissions", Long.class, SetRolePermissionsRequest.class)
                    .getAnnotation(PreAuthorize.class);
            PreAuthorize getAuth = RolePermissionController.class
                    .getMethod("getRolePermissions", Long.class)
                    .getAnnotation(PreAuthorize.class);
            PreAuthorize deleteAuth = RolePermissionController.class
                    .getMethod("deleteRolePermission", Long.class, Long.class)
                    .getAnnotation(PreAuthorize.class);

            org.junit.jupiter.api.Assertions.assertNotNull(setAuth);
            org.junit.jupiter.api.Assertions.assertEquals("hasRole('ADMIN')", setAuth.value());
            org.junit.jupiter.api.Assertions.assertNotNull(getAuth);
            org.junit.jupiter.api.Assertions.assertEquals("hasRole('ADMIN')", getAuth.value());
            org.junit.jupiter.api.Assertions.assertNotNull(deleteAuth);
            org.junit.jupiter.api.Assertions.assertEquals("hasRole('ADMIN')", deleteAuth.value());
        }
    }

}
