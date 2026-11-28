package com.example.drmayday.features.rbac.controller;

import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;
import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.features.rbac.service.RolePermissionService;
import com.example.drmayday.common.dto.BaseResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/roles/{role_id}/permissions")
@RequiredArgsConstructor
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    /**
     * RBAC_SET_ROLE_PERMISSIONS - Assigns a list of permissions to a role.
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> setRolePermissions(
            @PathVariable("role_id") String roleId,
            @RequestBody SetRolePermissionsRequest req) {
        rolePermissionService.setRolePermissions(roleId, req);
        return ResponseEntity.ok(BaseResponse.ok());
    }

    /**
     * RBAC_GET_ROLE_PERMISSION - Retrieves the permissions assigned to a role.
     */
    @GetMapping
    public ResponseEntity<BaseResponse<List<PermissionResponse>>> getRolePermissions(
            @PathVariable("role_id") String roleId) {
        List<PermissionResponse> list = rolePermissionService.getRolePermissions(roleId);
        return ResponseEntity.ok(BaseResponse.ok(list));
    }

    /**
     * RBAC_DELETE_ROLE_PERMISSIONS - Revokes a specific permission from a role.
     */
    @DeleteMapping("/{permission_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteRolePermission(
            @PathVariable("role_id") String roleId,
            @PathVariable("permission_id") String permissionId) {
        rolePermissionService.deleteRolePermission(roleId, permissionId);
        return ResponseEntity.ok(BaseResponse.ok());
    }
}
