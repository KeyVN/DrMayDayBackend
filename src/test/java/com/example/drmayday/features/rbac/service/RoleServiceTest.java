package com.example.drmayday.features.rbac.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.entity.Role;
import com.example.drmayday.features.rbac.dto.CreateRoleRequest;
import com.example.drmayday.features.rbac.dto.RoleDetailResponse;
import com.example.drmayday.features.rbac.dto.RoleResponse;
import com.example.drmayday.features.rbac.dto.RoleUpdateResponse;
import com.example.drmayday.features.rbac.dto.UpdateRoleRequest;
import com.example.drmayday.features.rbac.service.impl.RoleServiceImpl;
import com.example.drmayday.repository.RolePermissionRepository;
import com.example.drmayday.repository.RoleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RolePermissionRepository rolePermissionRepository;
    @InjectMocks
    private RoleServiceImpl roleService;

    private static Role role(Long id, String name) {
        OffsetDateTime now = OffsetDateTime.now();
        return Role.builder().roleId(id).name(name).displayName("Display " + name)
                .description("Description").createdAt(now).updatedAt(now).build();
    }

    private static void assertError(ErrorCode expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(
                AppException.class, exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("RBAC_CREATE_ROLE")
    class CreateRoleTests {
        @Test
        @DisplayName("[Happy Path] Valid input — creates role with a database ID")
        void createRole_validRequest_returnsCreatedRole() {
            when(roleRepository.existsByName("nurse")).thenReturn(false);
            when(roleRepository.saveAndFlush(any(Role.class))).thenAnswer(invocation -> {
                Role saved = invocation.getArgument(0);
                saved.setRoleId(5L);
                return saved;
            });

            RoleResponse result = roleService.createRole(CreateRoleRequest.builder()
                    .roleName(" nurse ").displayName(" Nurse ").description(" Care ").build());

            assertThat(result.getRoleId()).isEqualTo(5L);
            assertThat(result.getRoleName()).isEqualTo("nurse");
            assertThat(result.getDisplayName()).isEqualTo("Nurse");
            assertThat(result.getDescription()).isEqualTo("Care");
        }

        @Test
        @DisplayName("[Unhappy Path] Missing required name or display name — returns 2001")
        void createRole_missingRequiredField_throwsBadRequest() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> roleService.createRole(null));
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> roleService.createRole(
                    CreateRoleRequest.builder().roleName("nurse").build()));
            verify(roleRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate name or excessive length — rejects request")
        void createRole_invalidName_throwsClientError() {
            when(roleRepository.existsByName("admin")).thenReturn(true);
            assertError(ErrorCode.ROLE_ALREADY_EXISTS, () -> roleService.createRole(
                    CreateRoleRequest.builder().roleName("admin").displayName("Admin").build()));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> roleService.createRole(
                    CreateRoleRequest.builder().roleName("x".repeat(51)).displayName("Long").build()));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent unique-key violation — maps to 3107")
        void createRole_concurrentDuplicate_mapsToConflict() {
            when(roleRepository.existsByName("nurse")).thenReturn(false);
            when(roleRepository.saveAndFlush(any(Role.class))).thenThrow(
                    new DataIntegrityViolationException("uq_vai_tro_ten"));
            assertError(ErrorCode.ROLE_ALREADY_EXISTS, () -> roleService.createRole(
                    CreateRoleRequest.builder().roleName("nurse").displayName("Nurse").build()));
        }
    }

    @Nested
    @DisplayName("RBAC_LIST_ROLES")
    class ListRolesTests {
        @Test
        @DisplayName("[Happy Path] Keyword and page — returns paged roles")
        void listRoles_keywordAndPage_returnsPage() {
            when(roleRepository.searchRoles(eq("doctor"), any())).thenReturn(
                    new PageImpl<>(List.of(role(1L, "doctor")),
                            PageRequest.of(1, 5, Sort.by("roleId")), 6));
            var result = roleService.listRoles(" doctor ", 2, 5);
            assertThat(result.items()).hasSize(1);
            assertThat(result.items().get(0).getRoleId()).isEqualTo(1L);
            assertThat(result.page()).isEqualTo(2);
            assertThat(result.totalItems()).isEqualTo(6);
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid page bounds — returns 2003")
        void listRoles_invalidPage_throwsBadRequest() {
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> roleService.listRoles(null, 0, 20));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> roleService.listRoles(null, 1, 101));
        }
    }

    @Nested
    @DisplayName("RBAC_GET_ROLE_DETAIL")
    class GetRoleDetailTests {
        @Test
        @DisplayName("[Happy Path] Role with permissions — returns complete detail")
        void getRoleDetail_existingRole_returnsRoleAndPermissions() {
            when(roleRepository.findById(3L)).thenReturn(Optional.of(role(3L, "doctor")));
            when(rolePermissionRepository.findPermissionsByRoleId(3L)).thenReturn(List.of(
                    Permission.builder().permissionId(8L).name("read_records").build()));
            RoleDetailResponse response = roleService.getRoleDetail(3L);
            assertThat(response.roleName()).isEqualTo("doctor");
            assertThat(response.permissions()).extracting("permissionId").containsExactly(8L);
        }

        @Test
        @DisplayName("[Unhappy Path] Role does not exist — returns 3016")
        void getRoleDetail_missingRole_throwsNotFound() {
            when(roleRepository.findById(3L)).thenReturn(Optional.empty());
            assertError(ErrorCode.ROLE_NOT_FOUND, () -> roleService.getRoleDetail(3L));
        }
    }

    @Nested
    @DisplayName("RBAC_UPDATE_ROLE")
    class UpdateRoleTests {
        @Test
        @DisplayName("[Happy Path] Supplied description — updates only supplied field")
        void updateRole_descriptionProvided_preservesOtherFields() {
            Role existing = role(3L, "doctor");
            when(roleRepository.findById(3L)).thenReturn(Optional.of(existing));
            when(roleRepository.saveAndFlush(existing)).thenReturn(existing);
            UpdateRoleRequest request = new UpdateRoleRequest();
            request.setRoleDescription("Updated");

            RoleUpdateResponse result = roleService.updateRole(3L, request);
            assertThat(result.roleName()).isEqualTo("doctor");
            assertThat(existing.getDescription()).isEqualTo("Updated");
        }

        @Test
        @DisplayName("[Unhappy Path] Empty patch, missing role, or duplicate name — rejects update")
        void updateRole_invalidRequest_throwsClientError() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> roleService.updateRole(3L, new UpdateRoleRequest()));
            when(roleRepository.findById(3L)).thenReturn(Optional.empty());
            UpdateRoleRequest request = new UpdateRoleRequest();
            request.setDisplayName("Doctor");
            assertError(ErrorCode.ROLE_NOT_FOUND, () -> roleService.updateRole(3L, request));

            when(roleRepository.findById(3L)).thenReturn(Optional.of(role(3L, "doctor")));
            when(roleRepository.findByName("admin")).thenReturn(Optional.of(role(4L, "admin")));
            UpdateRoleRequest duplicate = new UpdateRoleRequest();
            duplicate.setRoleName("admin");
            assertError(ErrorCode.ROLE_ALREADY_EXISTS, () -> roleService.updateRole(3L, duplicate));
        }
    }

    @Nested
    @DisplayName("RBAC_DELETE_ROLE")
    class DeleteRoleTests {
        @Test
        @DisplayName("[Happy Path] Unused role — deletes role")
        void deleteRole_unusedRole_deletesEntity() {
            Role existing = role(3L, "doctor");
            when(roleRepository.findById(3L)).thenReturn(Optional.of(existing));
            roleService.deleteRole(3L);
            verify(roleRepository).delete(existing);
            verify(roleRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] System role cannot be renamed or deleted — returns SLIDE_CONFLICT")
        void systemRole_renameOrDelete_throwsConflict() {
            Role adminRole = role(1L, "admin");
            when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));

            UpdateRoleRequest renameReq = new UpdateRoleRequest();
            renameReq.setRoleName("super_admin");
            assertError(ErrorCode.SLIDE_CONFLICT, () -> roleService.updateRole(1L, renameReq));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> roleService.deleteRole(1L));
            verify(roleRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Exception Path] Account foreign-key violation — returns 3109")
        void deleteRole_roleInUse_mapsToConflict() {
            when(roleRepository.findById(3L)).thenReturn(Optional.of(role(3L, "doctor")));
            org.mockito.Mockito.doThrow(new DataIntegrityViolationException("fk_tai_khoan_vai_tro"))
                    .when(roleRepository).flush();
            assertError(ErrorCode.ROLE_IN_USE, () -> roleService.deleteRole(3L));
        }
    }
}
