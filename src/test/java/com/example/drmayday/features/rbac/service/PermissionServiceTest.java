package com.example.drmayday.features.rbac.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.features.rbac.dto.PermissionUpdateResponse;
import com.example.drmayday.features.rbac.dto.UpdatePermissionMetadataRequest;
import com.example.drmayday.repository.PermissionRepository;
import com.example.drmayday.features.rbac.service.impl.PermissionServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private PermissionRepository permissionRepository;
    @InjectMocks
    private PermissionServiceImpl permissionService;

    private static Permission permission() {
        OffsetDateTime now = OffsetDateTime.now();
        return Permission.builder().permissionId(10L).name("read_records")
                .permissionGroup("CLINICAL").description("Read patient records")
                .createdAt(now).updatedAt(now).build();
    }

    private static void assertError(ErrorCode expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(
                AppException.class, exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("RBAC_LIST_PERMISSIONS")
    class ListPermissionsTests {
        @Test
        @DisplayName("[Happy Path] Group, keyword and pagination — returns filtered page")
        void listPermissions_keywordAndPage_returnsFilteredPage() {
            when(permissionRepository.searchPermissions(eq("CLINICAL"), eq("record"), any())).thenReturn(
                    new PageImpl<>(List.of(permission()), PageRequest.of(0, 10, Sort.by("permissionId")), 1));
            var result = permissionService.listPermissions(" CLINICAL ", " record ", 1, 10);
            assertThat(result.items())
                    .extracting(item -> item == null ? null : item.getPermissionName())
                    .containsExactly("read_records");
            assertThat(result.totalItems()).isEqualTo(1);
        }

        @Test
        @DisplayName("[Alternate Path] No catalog matches — returns empty page")
        void listPermissions_noMatches_returnsEmptyPage() {
            when(permissionRepository.searchPermissions(isNull(), isNull(), any())).thenReturn(
                    new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
            assertThat(permissionService.listPermissions(null, null, 1, 20).items()).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid page bounds — returns 2003")
        void listPermissions_invalidPage_throwsBadRequest() {
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> permissionService.listPermissions(null, null, 0, 20));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> permissionService.listPermissions(null, null, 1, 101));
        }
    }

    @Nested
    @DisplayName("RBAC_GET_PERMISSION_DETAIL")
    class GetPermissionDetailTests {
        @Test
        @DisplayName("[Happy Path] Catalog ID exists — returns permission")
        void getPermissionDetail_existingPermission_returnsPermission() {
            when(permissionRepository.findById(10L)).thenReturn(Optional.of(permission()));
            PermissionResponse result = permissionService.getPermissionDetail(10L);
            assertThat(result.getPermissionId()).isEqualTo(10L);
            assertThat(result.getPermissionGroup()).isEqualTo("CLINICAL");
        }

        @Test
        @DisplayName("[Unhappy Path] Permission ID missing — returns 3017")
        void getPermissionDetail_missingPermission_throwsNotFound() {
            when(permissionRepository.findById(99L)).thenReturn(Optional.empty());
            assertError(ErrorCode.PERMISSION_NOT_FOUND, () -> permissionService.getPermissionDetail(99L));
        }
    }

    @Nested
    @DisplayName("RBAC_UPDATE_PERMISSION")
    class UpdatePermissionTests {
        @Test
        @DisplayName("[Happy Path] Group and description — updates metadata only")
        void updatePermission_metadataProvided_preservesSystemName() {
            Permission existing = permission();
            when(permissionRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(permissionRepository.saveAndFlush(existing)).thenReturn(existing);
            UpdatePermissionMetadataRequest request = new UpdatePermissionMetadataRequest();
            request.setPermissionGroup("ADMIN");
            request.setDescription("Updated");

            PermissionUpdateResponse result = permissionService.updatePermission(10L, request);
            assertThat(result.permissionName()).isEqualTo("read_records");
            assertThat(result.permissionGroup()).isEqualTo("ADMIN");
            assertThat(result.description()).isEqualTo("Updated");
        }

        @Test
        @DisplayName("[Alternate Path] Explicit null description — clears description")
        void updatePermission_nullDescription_clearsDescription() {
            Permission existing = permission();
            when(permissionRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(permissionRepository.saveAndFlush(existing)).thenReturn(existing);
            UpdatePermissionMetadataRequest request = new UpdatePermissionMetadataRequest();
            request.setDescription(null);
            permissionService.updatePermission(10L, request);
            assertThat(existing.getDescription()).isNull();
        }

        @Test
        @DisplayName("[Unhappy Path] Empty patch, unsupported name field, or missing permission — rejects update")
        void updatePermission_invalidRequest_throwsClientError() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> permissionService.updatePermission(10L, new UpdatePermissionMetadataRequest()));
            UpdatePermissionMetadataRequest unsupported = new UpdatePermissionMetadataRequest();
            unsupported.addUnsupportedField("permission_name", "new_name");
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> permissionService.updatePermission(10L, unsupported));
            when(permissionRepository.findById(99L)).thenReturn(Optional.empty());
            UpdatePermissionMetadataRequest request = new UpdatePermissionMetadataRequest();
            request.setDescription("Valid");
            assertError(ErrorCode.PERMISSION_NOT_FOUND, () -> permissionService.updatePermission(99L, request));
            verify(permissionRepository, never()).saveAndFlush(any(Permission.class));
        }
    }
}
