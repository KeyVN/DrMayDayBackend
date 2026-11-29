package com.example.drmayday.features.rbac.service;

import com.example.drmayday.features.rbac.dto.AssignedRolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;

public interface RolePermissionService {

    /** RBAC_ASSIGN_ROLE_PERMISSIONS - Replaces the permissions assigned to a role. */
    AssignedRolePermissionsResponse setRolePermissions(
            Long roleId, SetRolePermissionsRequest request, Long assignedByPersonId);

    /** RBAC_LIST_ROLE_PERMISSIONS - Lists assigned permissions and assignment metadata. */
    RolePermissionsResponse getRolePermissions(Long roleId);

    /** RBAC_REMOVE_ROLE_PERMISSION - Removes one permission assignment from a role. */
    void deleteRolePermission(Long roleId, Long permissionId);
}
