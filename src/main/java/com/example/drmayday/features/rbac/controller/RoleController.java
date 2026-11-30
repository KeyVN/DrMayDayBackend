package com.example.drmayday.features.rbac.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.rbac.dto.CreateRoleRequest;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.dto.RoleDetailResponse;
import com.example.drmayday.features.rbac.dto.RoleResponse;
import com.example.drmayday.features.rbac.dto.RoleUpdateResponse;
import com.example.drmayday.features.rbac.dto.UpdateRoleRequest;
import com.example.drmayday.features.rbac.service.RoleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    /** RBAC_CREATE_ROLE - Creates a new role. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<RoleResponse>> createRole(
            @Valid @RequestBody CreateRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(roleService.createRole(request)));
    }

    /** RBAC_LIST_ROLES - Lists roles with optional keyword search and pagination. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<RbacPageResponse<RoleResponse>>> listRoles(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        return ResponseEntity.ok(BaseResponse.ok(roleService.listRoles(keyword, page, pageSize)));
    }

    /** RBAC_GET_ROLE_DETAIL - Returns a role and its assigned permissions. */
    @GetMapping("/{role_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<RoleDetailResponse>> getRoleDetail(
            @PathVariable("role_id") Long roleId) {
        return ResponseEntity.ok(BaseResponse.ok(roleService.getRoleDetail(roleId)));
    }

    /** RBAC_UPDATE_ROLE - Partially updates a role. */
    @PutMapping("/{role_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<RoleUpdateResponse>> updateRole(
            @PathVariable("role_id") Long roleId,
            @Valid @RequestBody UpdateRoleRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(roleService.updateRole(roleId, request)));
    }

    /** RBAC_DELETE_ROLE - Deletes a role that is not assigned to an account. */
    @DeleteMapping("/{role_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteRole(@PathVariable("role_id") Long roleId) {
        roleService.deleteRole(roleId);
        return ResponseEntity.ok(BaseResponse.ok());
    }
}
