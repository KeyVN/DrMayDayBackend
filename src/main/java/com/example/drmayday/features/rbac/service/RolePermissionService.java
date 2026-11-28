package com.example.drmayday.features.rbac.service;

import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;
import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.RolePermission;
import com.example.drmayday.entity.RolePermissionId;
import com.example.drmayday.repository.PermissionRepository;
import com.example.drmayday.repository.RolePermissionRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.common.exception.BadRequestException;
import com.example.drmayday.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RolePermissionService {

    private static final Logger log = LoggerFactory.getLogger(RolePermissionService.class);
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    /**
     * RBAC_SET_ROLE_PERMISSIONS - Assigns a list of permissions to a role.
     */
    @Transactional
    public void setRolePermissions(String roleIdStr, SetRolePermissionsRequest req) {
        Long roleId = parseId(roleIdStr, "vai trò");

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vai trò với id: " + roleIdStr));

        if (req == null || req.getPermissionIds() == null) {
            throw new BadRequestException("Danh sách permission_ids không được để trống");
        }

        List<Long> permIds = new ArrayList<>();
        for (String pIdStr : req.getPermissionIds()) {
            if (pIdStr == null || pIdStr.trim().isEmpty()) {
                continue;
            }
            try {
                permIds.add(Long.parseLong(pIdStr.trim()));
            } catch (NumberFormatException e) {
                throw new BadRequestException("ID quyền hạn không hợp lệ: " + pIdStr);
            }
        }

        List<Long> distinctPermIds = permIds.stream().distinct().toList();
        if (!distinctPermIds.isEmpty()) {
            List<Permission> foundPerms = permissionRepository.findAllById(distinctPermIds);
            if (foundPerms.size() != distinctPermIds.size()) {
                throw new BadRequestException("Một hoặc nhiều quyền hạn không tồn tại trong hệ thống");
            }
        }

        // Remove the role's existing permission assignments.
        rolePermissionRepository.deleteByRoleId(roleId);

        // Save the new permission assignments.
        if (!distinctPermIds.isEmpty()) {
            OffsetDateTime now = OffsetDateTime.now();
            List<RolePermission> rolePermissions = distinctPermIds.stream()
                    .map(pId -> RolePermission.builder()
                            .id(new RolePermissionId(roleId, pId))
                            .assignedAt(now)
                            .build())
                    .toList();
            rolePermissionRepository.saveAll(rolePermissions);
        }

        log.info("Successfully assigned {} permissions to role id={} ({})",
                distinctPermIds.size(), roleId, role.getName());
    }

    /**
     * RBAC_GET_ROLE_PERMISSION - Retrieves the permissions assigned to a role.
     */
    @Transactional(readOnly = true)
    public List<PermissionResponse> getRolePermissions(String roleIdStr) {
        Long roleId = parseId(roleIdStr, "vai trò");

        roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vai trò với id: " + roleIdStr));

        List<Permission> permissions = rolePermissionRepository.findPermissionsByRoleId(roleId);
        return permissions.stream()
                .map(PermissionResponse::fromEntity)
                .toList();
    }

    /**
     * RBAC_DELETE_ROLE_PERMISSIONS - Revokes a specific permission from a role.
     */
    @Transactional
    public void deleteRolePermission(String roleIdStr, String permissionIdStr) {
        Long roleId = parseId(roleIdStr, "vai trò");
        Long permissionId = parseId(permissionIdStr, "quyền hạn");

        roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vai trò với id: " + roleIdStr));

        permissionRepository.findById(permissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy quyền hạn với id: " + permissionIdStr));

        if (!rolePermissionRepository.existsByIdRoleIdAndIdPermissionId(roleId, permissionId)) {
            throw new ResourceNotFoundException(String.format("Vai trò id=%d chưa được gán quyền hạn id=%d", roleId, permissionId));
        }

        rolePermissionRepository.deleteByRoleIdAndPermissionId(roleId, permissionId);
        log.info("Successfully revoked permission id={} from role id={}", permissionId, roleId);
    }

    private Long parseId(String idStr, String entityName) {
        if (idStr == null || idStr.trim().isEmpty()) {
            throw new BadRequestException("ID " + entityName + " không được để trống");
        }
        try {
            return Long.parseLong(idStr.trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException("ID " + entityName + " không hợp lệ: " + idStr);
        }
    }
}
