package com.example.drmayday.features.rbac.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.features.rbac.dto.PermissionUpdateResponse;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.dto.UpdatePermissionMetadataRequest;
import com.example.drmayday.features.rbac.service.PermissionService;
import com.example.drmayday.repository.PermissionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
public class PermissionServiceImpl implements PermissionService {

    private final PermissionRepository permissionRepository;

    public PermissionServiceImpl(PermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    /** RBAC_LIST_PERMISSIONS - Lists catalog permissions with optional filters and pagination. */
    @Override
    @Transactional(readOnly = true)
    public RbacPageResponse<PermissionResponse> listPermissions(
            String permissionGroup, String keyword, int page, int pageSize) {
        Pageable pageable = pageable(page, pageSize);
        Page<Permission> permissions = permissionRepository.searchPermissions(
                normalize(permissionGroup), normalize(keyword), pageable);
        return new RbacPageResponse<>(
                permissions.map(PermissionResponse::fromEntity).getContent(),
                page,
                pageSize,
                permissions.getTotalElements(),
                permissions.getTotalPages());
    }

    /** RBAC_GET_PERMISSION_DETAIL - Returns a catalog permission by ID. */
    @Override
    @Transactional(readOnly = true)
    public PermissionResponse getPermissionDetail(Long permissionId) {
        return permissionRepository.findById(permissionId)
                .map(PermissionResponse::fromEntity)
                .orElseThrow(() -> new AppException(ErrorCode.PERMISSION_NOT_FOUND));
    }

    /** RBAC_UPDATE_PERMISSION - Updates permission metadata without changing its system-defined name. */
    @Override
    @Transactional
    public PermissionUpdateResponse updatePermission(Long permissionId, UpdatePermissionMetadataRequest request) {
        if (request == null || request.getUnsupportedFields().size() > 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        if (!request.hasUpdates()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        Permission permission = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new AppException(ErrorCode.PERMISSION_NOT_FOUND));

        if (request.hasPermissionGroup()) {
            String permissionGroup = normalize(request.getPermissionGroup());
            if (permissionGroup != null && permissionGroup.length() > 100) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
            }
            permission.setPermissionGroup(permissionGroup);
        }
        if (request.hasDescription()) {
            permission.setDescription(request.getDescription());
        }
        permission.setUpdatedAt(OffsetDateTime.now());
        return PermissionUpdateResponse.fromEntity(permissionRepository.saveAndFlush(permission));
    }

    private Pageable pageable(int page, int pageSize) {
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        return PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.ASC, "permissionId"));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
