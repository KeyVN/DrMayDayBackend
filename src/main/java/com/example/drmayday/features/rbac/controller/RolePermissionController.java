package com.example.drmayday.features.rbac.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.features.rbac.dto.AssignedRolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.RolePermissionsResponse;
import com.example.drmayday.features.rbac.dto.SetRolePermissionsRequest;
import com.example.drmayday.features.rbac.service.RolePermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/roles/{role_id}/permissions")
@RequiredArgsConstructor
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    /** RBAC_ASSIGN_ROLE_PERMISSIONS - Replaces the permissions assigned to a role. */
    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<AssignedRolePermissionsResponse>> setRolePermissions(
            @PathVariable("role_id") Long roleId,
            @Valid @RequestBody SetRolePermissionsRequest request) {
        AssignedRolePermissionsResponse response = rolePermissionService.setRolePermissions(
                roleId, request, SecurityUtils.getCurrentUser().getPersonId());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    /** RBAC_LIST_ROLE_PERMISSIONS - Lists assigned permissions and assignment metadata. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<RolePermissionsResponse>> getRolePermissions(
            @PathVariable("role_id") Long roleId) {
        return ResponseEntity.ok(BaseResponse.ok(rolePermissionService.getRolePermissions(roleId)));
    }

    /** RBAC_REMOVE_ROLE_PERMISSION - Removes one permission assignment from a role. */
    @DeleteMapping("/{permission_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteRolePermission(
            @PathVariable("role_id") Long roleId,
            @PathVariable("permission_id") Long permissionId) {
        rolePermissionService.deleteRolePermission(roleId, permissionId);
        return ResponseEntity.ok(BaseResponse.ok());
    }
}
