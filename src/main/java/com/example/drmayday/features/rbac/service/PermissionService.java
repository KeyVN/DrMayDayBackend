package com.example.drmayday.features.rbac.service;

import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.features.rbac.dto.PermissionUpdateResponse;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.dto.UpdatePermissionMetadataRequest;

public interface PermissionService {

    /** RBAC_LIST_PERMISSIONS - Lists catalog permissions with optional filters and pagination. */
    RbacPageResponse<PermissionResponse> listPermissions(
            String permissionGroup, String keyword, int page, int pageSize);

    /** RBAC_GET_PERMISSION_DETAIL - Returns a catalog permission by ID. */
    PermissionResponse getPermissionDetail(Long permissionId);

    /** RBAC_UPDATE_PERMISSION - Updates permission metadata without changing its system-defined name. */
    PermissionUpdateResponse updatePermission(Long permissionId, UpdatePermissionMetadataRequest request);
}
