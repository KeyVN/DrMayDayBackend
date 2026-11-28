package com.example.drmayday.features.rbac.service;

import com.example.drmayday.common.exception.BadRequestException;
import com.example.drmayday.common.exception.ResourceNotFoundException;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.RolePermission;
import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;
import com.example.drmayday.repository.PermissionRepository;
import com.example.drmayday.repository.RolePermissionRepository;
import com.example.drmayday.repository.RoleRepository;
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
    private static final Long FIRST_PERMISSION_ID = 10L;
    private static final Long SECOND_PERMISSION_ID = 11L;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PermissionRepository permissionRepository;

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @InjectMocks
    private RolePermissionService rolePermissionService;

    private static Role role() {
        return Role.builder().roleId(ROLE_ID).name("doctor").displayName("Doctor").build();
    }

    private static Permission permission(Long id, String name) {
        OffsetDateTime now = OffsetDateTime.now();
        return Permission.builder()
                .permissionId(id)
                .name(name)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    @Nested
    @DisplayName("setRolePermissions")
    class SetRolePermissionsTests {

        @Test
        @DisplayName("[Happy Path] Valid IDs with duplicates — replaces assignments with unique permissions")
        void setRolePermissions_validIds_replacesWithUniquePermissions() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.findAllById(List.of(FIRST_PERMISSION_ID, SECOND_PERMISSION_ID)))
                    .thenReturn(List.of(
                            permission(FIRST_PERMISSION_ID, "read"),
                            permission(SECOND_PERMISSION_ID, "write")));
            List<RolePermission> assignments = new java.util.ArrayList<>();
            when(rolePermissionRepository.saveAll(any())).thenAnswer(invocation -> {
                assignments.addAll(invocation.getArgument(0));
                return invocation.getArgument(0);
            });

            rolePermissionService.setRolePermissions("4", SetRolePermissionsRequest.builder()
                    .permissionIds(List.of("10", "10", " ", "11"))
                    .build());

            verify(rolePermissionRepository).deleteByRoleId(ROLE_ID);
            assertThat(assignments).hasSize(2);
            assertThat(assignments).extracting(assignment -> assignment.getId().getPermissionId())
                    .containsExactly(FIRST_PERMISSION_ID, SECOND_PERMISSION_ID);
            assertThat(assignments).allSatisfy(assignment -> assertThat(assignment.getAssignedAt()).isNotNull());
        }

        @Test
        @DisplayName("[Alternate Path] Empty permission list — clears existing assignments")
        void setRolePermissions_emptyList_clearsAssignments() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));

            rolePermissionService.setRolePermissions("4", SetRolePermissionsRequest.builder()
                    .permissionIds(List.of())
                    .build());

            verify(rolePermissionRepository).deleteByRoleId(ROLE_ID);
            verify(rolePermissionRepository, never()).saveAll(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid permission ID — rejects without replacing assignments")
        void setRolePermissions_invalidPermissionId_rejectsRequest() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));

            assertThatThrownBy(() -> rolePermissionService.setRolePermissions("4",
                    SetRolePermissionsRequest.builder().permissionIds(List.of("not-a-number")).build()))
                    .isInstanceOf(BadRequestException.class);

            verify(rolePermissionRepository, never()).deleteByRoleId(ROLE_ID);
            verify(rolePermissionRepository, never()).saveAll(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Role does not exist — returns not found")
        void setRolePermissions_missingRole_returnsNotFound() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> rolePermissionService.setRolePermissions("4",
                    SetRolePermissionsRequest.builder().permissionIds(List.of("10")).build()))
                    .isInstanceOf(ResourceNotFoundException.class);

            verify(rolePermissionRepository, never()).deleteByRoleId(ROLE_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] One or more permissions do not exist — rejects request")
        void setRolePermissions_missingPermission_rejectsRequest() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.findAllById(List.of(FIRST_PERMISSION_ID))).thenReturn(List.of());

            assertThatThrownBy(() -> rolePermissionService.setRolePermissions("4",
                    SetRolePermissionsRequest.builder().permissionIds(List.of("10")).build()))
                    .isInstanceOf(BadRequestException.class);

            verify(rolePermissionRepository, never()).deleteByRoleId(ROLE_ID);
        }

        @Test
        @DisplayName("[Exception Path] Repository fails — propagates original exception")
        void setRolePermissions_repositoryThrows_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(roleRepository.findById(ROLE_ID)).thenThrow(failure);

            assertThatThrownBy(() -> rolePermissionService.setRolePermissions("4",
                    SetRolePermissionsRequest.builder().permissionIds(List.of()).build()))
                    .isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("getRolePermissions")
    class GetRolePermissionsTests {

        @Test
        @DisplayName("[Happy Path] Role exists — returns mapped permissions")
        void getRolePermissions_existingRole_returnsPermissions() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(rolePermissionRepository.findPermissionsByRoleId(ROLE_ID)).thenReturn(List.of(
                    permission(FIRST_PERMISSION_ID, "read"),
                    permission(SECOND_PERMISSION_ID, "write")));

            List<PermissionResponse> response = rolePermissionService.getRolePermissions("4");

            assertThat(response).extracting("permissionId")
                    .containsExactly("10", "11");
            assertThat(response).extracting("permissionName")
                    .containsExactly("read", "write");
        }

        @Test
        @DisplayName("[Alternate Path] Role has no permissions — returns an empty list")
        void getRolePermissions_emptyRole_returnsEmptyList() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(rolePermissionRepository.findPermissionsByRoleId(ROLE_ID)).thenReturn(List.of());

            assertThat(rolePermissionService.getRolePermissions("4")).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Role does not exist — returns not found")
        void getRolePermissions_missingRole_returnsNotFound() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> rolePermissionService.getRolePermissions("4"))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("[Exception Path] Repository fails — propagates original exception")
        void getRolePermissions_repositoryThrows_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(roleRepository.findById(ROLE_ID)).thenThrow(failure);

            assertThatThrownBy(() -> rolePermissionService.getRolePermissions("4")).isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("deleteRolePermission")
    class DeleteRolePermissionTests {

        @Test
        @DisplayName("[Happy Path] Assigned permission — deletes the role-permission relation")
        void deleteRolePermission_assignedPermission_deletesRelation() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.findById(FIRST_PERMISSION_ID))
                    .thenReturn(Optional.of(permission(FIRST_PERMISSION_ID, "read")));
            when(rolePermissionRepository.existsByIdRoleIdAndIdPermissionId(ROLE_ID, FIRST_PERMISSION_ID))
                    .thenReturn(true);

            rolePermissionService.deleteRolePermission("4", "10");

            verify(rolePermissionRepository).deleteByRoleIdAndPermissionId(ROLE_ID, FIRST_PERMISSION_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] Relation is not assigned — returns not found")
        void deleteRolePermission_unassignedPermission_returnsNotFound() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(permissionRepository.findById(FIRST_PERMISSION_ID))
                    .thenReturn(Optional.of(permission(FIRST_PERMISSION_ID, "read")));
            when(rolePermissionRepository.existsByIdRoleIdAndIdPermissionId(ROLE_ID, FIRST_PERMISSION_ID))
                    .thenReturn(false);

            assertThatThrownBy(() -> rolePermissionService.deleteRolePermission("4", "10"))
                    .isInstanceOf(ResourceNotFoundException.class);

            verify(rolePermissionRepository, never())
                    .deleteByRoleIdAndPermissionId(ROLE_ID, FIRST_PERMISSION_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] Role or permission does not exist — returns not found")
        void deleteRolePermission_missingRole_returnsNotFound() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> rolePermissionService.deleteRolePermission("4", "10"))
                    .isInstanceOf(ResourceNotFoundException.class);

            verify(permissionRepository, never()).findById(any());
        }

        @Test
        @DisplayName("[Exception Path] Repository fails — propagates original exception")
        void deleteRolePermission_repositoryThrows_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(roleRepository.findById(ROLE_ID)).thenThrow(failure);

            assertThatThrownBy(() -> rolePermissionService.deleteRolePermission("4", "10"))
                    .isSameAs(failure);
        }
    }
}
