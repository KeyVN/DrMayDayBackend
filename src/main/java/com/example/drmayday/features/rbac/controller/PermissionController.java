package com.example.drmayday.features.rbac.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.rbac.dto.PermissionResponse;
import com.example.drmayday.features.rbac.dto.PermissionUpdateResponse;
import com.example.drmayday.features.rbac.dto.RbacPageResponse;
import com.example.drmayday.features.rbac.dto.UpdatePermissionMetadataRequest;
import com.example.drmayday.features.rbac.service.PermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final PermissionService permissionService;

    /** RBAC_LIST_PERMISSIONS - Lists catalog permissions with optional filters and pagination. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<RbacPageResponse<PermissionResponse>>> listPermissions(
            @RequestParam(name = "permission_group", required = false) String permissionGroup,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        return ResponseEntity.ok(BaseResponse.ok(
                permissionService.listPermissions(permissionGroup, keyword, page, pageSize)));
    }

    /** RBAC_GET_PERMISSION_DETAIL - Returns a catalog permission by ID. */
    @GetMapping("/{permission_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<PermissionResponse>> getPermissionDetail(
            @PathVariable("permission_id") Long permissionId) {
        return ResponseEntity.ok(BaseResponse.ok(permissionService.getPermissionDetail(permissionId)));
    }

    /** RBAC_UPDATE_PERMISSION - Updates permission metadata without changing its system-defined name. */
    @PutMapping("/{permission_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<PermissionUpdateResponse>> updatePermission(
            @PathVariable("permission_id") Long permissionId,
            @Valid @RequestBody UpdatePermissionMetadataRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(permissionService.updatePermission(permissionId, request)));
    }
}
