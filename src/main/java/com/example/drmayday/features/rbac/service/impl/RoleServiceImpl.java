package com.example.drmayday.features.rbac.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Role;
import com.example.drmayday.features.rbac.dto.CreateRoleRequest;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.dto.RoleDetailResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionSummaryResponse;
import com.example.drmayday.features.rbac.dto.RoleResponse;
import com.example.drmayday.features.rbac.dto.RoleUpdateResponse;
import com.example.drmayday.features.rbac.dto.UpdateRoleRequest;
import com.example.drmayday.features.rbac.service.RoleService;
import com.example.drmayday.repository.RolePermissionRepository;
import com.example.drmayday.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private static final Set<String> SYSTEM_ROLES = Set.of("admin", "bac_si", "dieu_duong", "benh_nhan");

    private static final int ROLE_NAME_MAX_LENGTH = 50;
    private static final int DISPLAY_NAME_MAX_LENGTH = 100;

    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;

    /** RBAC_CREATE_ROLE - Creates a new role. */
    @Override
    @Transactional
    public RoleResponse createRole(CreateRoleRequest request) {
        if (request == null || request.getRoleName() == null || request.getRoleName().isBlank()
                || request.getDisplayName() == null || request.getDisplayName().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String roleName = request.getRoleName().trim();
        String displayName = request.getDisplayName().trim();
        validateRoleName(roleName);
        validateDisplayName(displayName);
        if (roleRepository.existsByName(roleName)) {
            throw new AppException(ErrorCode.ROLE_ALREADY_EXISTS);
        }

        OffsetDateTime now = OffsetDateTime.now();
        Role role = Role.builder()
                .name(roleName)
                .displayName(displayName)
                .description(trimToNull(request.getDescription()))
                .createdAt(now)
                .updatedAt(now)
                .build();

        try {
            return RoleResponse.fromEntity(roleRepository.saveAndFlush(role));
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "uq_vai_tro_ten")) {
                throw new AppException(ErrorCode.ROLE_ALREADY_EXISTS);
            }
            throw exception;
        }
    }

    /** RBAC_LIST_ROLES - Lists roles with optional keyword search and pagination. */
    @Override
    @Transactional(readOnly = true)
    public RbacPageResponse<RoleResponse> listRoles(String keyword, int page, int pageSize) {
        Pageable pageable = pageable(page, pageSize, "roleId");
        Page<Role> roles = roleRepository.searchRoles(normalize(keyword), pageable);
        return pageResponse(roles, page, pageSize, RoleResponse::fromEntity);
    }

    /** RBAC_GET_ROLE_DETAIL - Returns a role and its assigned permissions. */
    @Override
    @Transactional(readOnly = true)
    public RoleDetailResponse getRoleDetail(Long roleId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_FOUND));
        List<RolePermissionSummaryResponse> permissions = rolePermissionRepository.findPermissionsByRoleId(roleId).stream()
                .map(RolePermissionSummaryResponse::fromEntity)
                .toList();
        return RoleDetailResponse.fromEntity(role, permissions);
    }

    /** RBAC_UPDATE_ROLE - Partially updates a role. */
    @Override
    @Transactional
    public RoleUpdateResponse updateRole(Long roleId, UpdateRoleRequest request) {
        if (request == null || !request.hasUpdates()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_FOUND));

        if (request.getRoleName() != null) {
            String roleName = request.getRoleName().trim();
            validateRoleName(roleName);
            if (role.getName() != null
                    && SYSTEM_ROLES.contains(role.getName().toLowerCase(Locale.ROOT))
                    && !role.getName().equalsIgnoreCase(roleName)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT, "Không thể đổi tên vai trò hệ thống mặc định");
            }
            roleRepository.findByName(roleName)
                    .filter(existing -> !existing.getRoleId().equals(roleId))
                    .ifPresent(existing -> {
                        throw new AppException(ErrorCode.ROLE_ALREADY_EXISTS);
                    });
            role.setName(roleName);
        }
        if (request.getDisplayName() != null) {
            String displayName = request.getDisplayName().trim();
            validateDisplayName(displayName);
            role.setDisplayName(displayName);
        }
        if (request.hasRoleDescription()) {
            role.setDescription(trimToNull(request.getRoleDescription()));
        }
        role.setUpdatedAt(OffsetDateTime.now());

        try {
            return RoleUpdateResponse.fromEntity(roleRepository.saveAndFlush(role));
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "uq_vai_tro_ten")) {
                throw new AppException(ErrorCode.ROLE_ALREADY_EXISTS);
            }
            throw exception;
        }
    }

    /** RBAC_DELETE_ROLE - Deletes a role that is not assigned to an account. */
    @Override
    @Transactional
    public void deleteRole(Long roleId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_FOUND));
        if (role.getName() != null && SYSTEM_ROLES.contains(role.getName().toLowerCase(Locale.ROOT))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Không thể xóa vai trò hệ thống mặc định");
        }
        try {
            roleRepository.delete(role);
            roleRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "fk_tai_khoan_vai_tro")) {
                throw new AppException(ErrorCode.ROLE_IN_USE);
            }
            throw exception;
        }
    }

    private void validateRoleName(String roleName) {
        if (roleName.isBlank() || roleName.length() > ROLE_NAME_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
    }

    private void validateDisplayName(String displayName) {
        if (displayName.isBlank() || displayName.length() > DISPLAY_NAME_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
    }

    private Pageable pageable(int page, int pageSize, String sortProperty) {
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        return PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.ASC, sortProperty));
    }

    private <S, T> RbacPageResponse<T> pageResponse(
            Page<S> source, int page, int pageSize, java.util.function.Function<S, T> mapper) {
        return new RbacPageResponse<>(source.map(mapper).getContent(), page, pageSize,
                source.getTotalElements(), source.getTotalPages());
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String trimToNull(String value) {
        return normalize(value);
    }

    private boolean hasConstraint(Throwable throwable, String constraintName) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(constraintName)) {
                return true;
            }
        }
        return false;
    }
}
