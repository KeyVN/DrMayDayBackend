package com.example.drmayday.features.rbac.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.RolePermission;
import com.example.drmayday.entity.RolePermissionId;
import com.example.drmayday.features.rbac.dto.AssignedRolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;
import com.example.drmayday.repository.PermissionRepository;
import com.example.drmayday.repository.RolePermissionRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.features.rbac.service.impl.RolePermissionServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolePermissionServiceTest {

    private static final Long ROLE_ID = 4L;
    private static final Long PERMISSION_ID = 10L;

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PermissionRepository permissionRepository;
    @Mock
    private RolePermissionRepository rolePermissionRepository;
    @InjectMocks
    private RolePermissionServiceImpl rolePermissionService;

    private static Role role() {
        return Role.builder().roleId(ROLE_ID).name("doctor").displayName("Doctor").build();
    }

    private static Permission permission(Long id) {
        return Permission.builder().permissionId(id).name("read_records")
                .permissionGroup("CLINICAL").description("Read records").build();
    }

    private static void assertError(ErrorCode expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(
                AppException.class, exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("RBAC_ASSIGN_ROLE_PERMISSIONS")
    class SetRolePermissionsTests {
        @Test
        @DisplayName("[Happy Path] Existing role and unique permission IDs — replaces assignments and records actor")
        void setRolePermissions_validRequest_replacesAssignments() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.findAllById(List.of(PERMISSION_ID))).thenReturn(List.of(permission(PERMISSION_ID)));
            when(rolePermissionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(rolePermissionRepository.findLatestAssignedAtByRoleId(ROLE_ID)).thenReturn(OffsetDateTime.now());

            AssignedRolePermissionsResponse response = rolePermissionService.setRolePermissions(
                    ROLE_ID, SetRolePermissionsRequest.builder()
                            .permissionIds(List.of(PERMISSION_ID, PERMISSION_ID)).build(), 25L);

            verify(rolePermissionRepository).deleteByRoleId(ROLE_ID);
            verify(rolePermissionRepository).saveAll(any());
            assertThat(response.roleId()).isEqualTo(ROLE_ID);
            assertThat(response.permissionIds()).containsExactly(PERMISSION_ID);
            assertThat(response.assignedAt()).isNotNull();
        }

        @Test
        @DisplayName("[Alternate Path] Empty permission IDs — clears all assignments")
        void setRolePermissions_emptyRequest_clearsAssignments() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(rolePermissionRepository.currentDatabaseTime()).thenReturn(OffsetDateTime.now());
            AssignedRolePermissionsResponse response = rolePermissionService.setRolePermissions(
                    ROLE_ID, SetRolePermissionsRequest.builder().permissionIds(List.of()).build(), null);
            verify(rolePermissionRepository).deleteByRoleId(ROLE_ID);
            verify(rolePermissionRepository, never()).saveAll(any());
            assertThat(response.permissionIds()).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Missing role, missing permissions, or null ID — leaves assignments unchanged")
        void setRolePermissions_invalidRequest_doesNotReplaceAssignments() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());
            assertError(ErrorCode.ROLE_NOT_FOUND, () -> rolePermissionService.setRolePermissions(
                    ROLE_ID, SetRolePermissionsRequest.builder().permissionIds(List.of()).build(), null));
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.findAllById(List.of(PERMISSION_ID))).thenReturn(List.of());
            assertError(ErrorCode.PERMISSION_NOT_FOUND, () -> rolePermissionService.setRolePermissions(
                    ROLE_ID, SetRolePermissionsRequest.builder().permissionIds(List.of(PERMISSION_ID)).build(), null));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> rolePermissionService.setRolePermissions(
                    ROLE_ID, SetRolePermissionsRequest.builder().permissionIds(java.util.Arrays.asList((Long) null)).build(), null));
            verify(rolePermissionRepository, never()).deleteByRoleId(ROLE_ID);
        }
    }

    @Nested
    @DisplayName("RBAC_LIST_ROLE_PERMISSIONS")
    class GetRolePermissionsTests {
        @Test
        @DisplayName("[Happy Path] Role assignments exist — returns permission and assignment metadata")
        void getRolePermissions_assignedPermissions_returnsMetadata() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            RolePermission assignment = RolePermission.builder()
                    .id(new RolePermissionId(ROLE_ID, PERMISSION_ID))
                    .permission(permission(PERMISSION_ID))
                    .assignedAt(OffsetDateTime.now())
                    .assignedByPersonId(25L)
                    .build();
            when(rolePermissionRepository.findRolePermissionsWithPermissions(ROLE_ID)).thenReturn(List.of(assignment));

            RolePermissionsResponse response = rolePermissionService.getRolePermissions(ROLE_ID);
            assertThat(response.roleId()).isEqualTo(ROLE_ID);
            assertThat(response.permissions()).hasSize(1);
            assertThat(response.permissions().get(0).assignedByPersonId()).isEqualTo(25L);
            assertThat(response.permissions().get(0).permissionName()).isEqualTo("read_records");
        }

        @Test
        @DisplayName("[Alternate Path] Role has no assignments — returns empty list")
        void getRolePermissions_emptyRole_returnsEmptyList() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(rolePermissionRepository.findRolePermissionsWithPermissions(ROLE_ID)).thenReturn(List.of());
            assertThat(rolePermissionService.getRolePermissions(ROLE_ID).permissions()).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Role missing — returns 3016")
        void getRolePermissions_missingRole_throwsNotFound() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());
            assertError(ErrorCode.ROLE_NOT_FOUND, () -> rolePermissionService.getRolePermissions(ROLE_ID));
        }
    }

    @Nested
    @DisplayName("RBAC_REMOVE_ROLE_PERMISSION")
    class DeleteRolePermissionTests {
        @Test
        @DisplayName("[Happy Path] Permission exists — removes relationship only")
        void deleteRolePermission_existingPermission_removesAssignment() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.existsById(PERMISSION_ID)).thenReturn(true);
            rolePermissionService.deleteRolePermission(ROLE_ID, PERMISSION_ID);
            verify(rolePermissionRepository).deleteByRoleIdAndPermissionId(ROLE_ID, PERMISSION_ID);
            verify(permissionRepository, never()).delete(any(Permission.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Permission missing — returns 3017")
        void deleteRolePermission_missingPermission_throwsNotFound() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.existsById(PERMISSION_ID)).thenReturn(false);
            assertError(ErrorCode.PERMISSION_NOT_FOUND,
                    () -> rolePermissionService.deleteRolePermission(ROLE_ID, PERMISSION_ID));
            verify(rolePermissionRepository, never()).deleteByRoleIdAndPermissionId(ROLE_ID, PERMISSION_ID);
        }
    }
}
