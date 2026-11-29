package com.example.drmayday.features.rbac.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.entity.RolePermission;
import com.example.drmayday.entity.RolePermissionId;
import com.example.drmayday.features.rbac.dto.AssignedRolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionItemResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;
import com.example.drmayday.features.rbac.service.RolePermissionService;
import com.example.drmayday.repository.PermissionRepository;
import com.example.drmayday.repository.RolePermissionRepository;
import com.example.drmayday.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RolePermissionServiceImpl implements RolePermissionService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    /** RBAC_ASSIGN_ROLE_PERMISSIONS - Replaces the permissions assigned to a role. */
    @Override
    @Transactional
    public AssignedRolePermissionsResponse setRolePermissions(
            Long roleId, SetRolePermissionsRequest request, Long assignedByPersonId) {
        requireRole(roleId);
        if (request == null || request.getPermissionIds() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        if (request.getPermissionIds().stream().anyMatch(permissionId -> permissionId == null || permissionId <= 0)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        List<Long> permissionIds = request.getPermissionIds().stream()
                .distinct()
                .sorted()
                .toList();

        List<Permission> permissions = permissionRepository.findAllById(permissionIds);
        if (permissions.size() != permissionIds.size()) {
            throw new AppException(ErrorCode.PERMISSION_NOT_FOUND);
        }

        OffsetDateTime assignedAt;
        rolePermissionRepository.deleteByRoleId(roleId);
        if (!permissionIds.isEmpty()) {
            List<RolePermission> assignments = permissionIds.stream()
                    .map(permissionId -> RolePermission.builder()
                            .id(new RolePermissionId(roleId, permissionId))
                            .assignedByPersonId(assignedByPersonId)
                            .build())
                    .toList();
            rolePermissionRepository.saveAll(assignments);
            rolePermissionRepository.flush();
            assignedAt = rolePermissionRepository.findLatestAssignedAtByRoleId(roleId);
        } else {
            assignedAt = rolePermissionRepository.currentDatabaseTime();
        }
        if (assignedAt == null) {
            throw new IllegalStateException("Database did not return role-permission assignment time");
        }
        return new AssignedRolePermissionsResponse(roleId, permissionIds, assignedAt);
    }

    /** RBAC_LIST_ROLE_PERMISSIONS - Lists assigned permissions and assignment metadata. */
    @Override
    @Transactional(readOnly = true)
    public RolePermissionsResponse getRolePermissions(Long roleId) {
        requireRole(roleId);
        List<RolePermissionItemResponse> permissions =
                rolePermissionRepository.findRolePermissionsWithPermissions(roleId).stream()
                        .map(RolePermissionItemResponse::fromEntity)
                        .toList();
        return new RolePermissionsResponse(roleId, permissions);
    }

    /** RBAC_REMOVE_ROLE_PERMISSION - Removes one permission assignment from a role. */
    @Override
    @Transactional
    public void deleteRolePermission(Long roleId, Long permissionId) {
        requireRole(roleId);
        if (permissionId == null || permissionId <= 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        if (!permissionRepository.existsById(permissionId)) {
            throw new AppException(ErrorCode.PERMISSION_NOT_FOUND);
        }
        rolePermissionRepository.deleteByRoleIdAndPermissionId(roleId, permissionId);
    }

    private void requireRole(Long roleId) {
        if (roleId == null || roleId <= 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        if (roleRepository.findById(roleId).isEmpty()) {
            throw new AppException(ErrorCode.ROLE_NOT_FOUND);
        }
    }
}
