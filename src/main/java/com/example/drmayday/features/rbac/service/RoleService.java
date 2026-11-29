package com.example.drmayday.features.rbac.service;

import com.example.drmayday.features.rbac.dto.CreateRoleRequest;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.dto.RoleDetailResponse;
import com.example.drmayday.features.rbac.dto.RoleResponse;
import com.example.drmayday.features.rbac.dto.RoleUpdateResponse;
import com.example.drmayday.features.rbac.dto.UpdateRoleRequest;

public interface RoleService {

    /** RBAC_CREATE_ROLE - Creates a new role. */
    RoleResponse createRole(CreateRoleRequest request);

    /** RBAC_LIST_ROLES - Lists roles with optional keyword search and pagination. */
    RbacPageResponse<RoleResponse> listRoles(String keyword, int page, int pageSize);

    /** RBAC_GET_ROLE_DETAIL - Returns a role and its assigned permissions. */
    RoleDetailResponse getRoleDetail(Long roleId);

    /** RBAC_UPDATE_ROLE - Partially updates a role. */
    RoleUpdateResponse updateRole(Long roleId, UpdateRoleRequest request);

    /** RBAC_DELETE_ROLE - Deletes a role that is not assigned to an account. */
    void deleteRole(Long roleId);
}
