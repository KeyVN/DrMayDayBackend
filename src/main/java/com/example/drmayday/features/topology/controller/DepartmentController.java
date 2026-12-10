package com.example.drmayday.features.topology.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.topology.dto.CreateDepartmentRequest;
import com.example.drmayday.features.topology.dto.DepartmentResponse;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateDepartmentRequest;
import com.example.drmayday.features.topology.service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Controller for department management (Topology module).
 */
@RestController
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    /** TOPOLOGY_CREATE_DEPARTMENT - Creates a department under an existing branch. */
    @PostMapping("/api/v1/branches/{branch_id}/departments")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<DepartmentResponse>> createDepartment(
            @PathVariable("branch_id") Long branchId,
            @Valid @RequestBody CreateDepartmentRequest request) {
        DepartmentResponse response = departmentService.createDepartment(branchId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response));
    }

    /** TOPOLOGY_LIST_DEPARTMENTS - Lists filtered and paginated departments in a branch. */
    @GetMapping("/api/v1/branches/{branch_id}/departments")
    public ResponseEntity<BaseResponse<TopologyPageResponse<DepartmentResponse>>> listDepartments(
            @PathVariable("branch_id") Long branchId,
            @RequestParam(name = "active", required = false) Boolean active,
            @RequestParam(name = "is_active", required = false) Boolean isActive,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        Boolean resolvedActive = active != null ? active : isActive;
        return ResponseEntity.ok(BaseResponse.success(
                departmentService.listDepartments(branchId, resolvedActive, keyword, page, pageSize)));
    }

    /** TOPOLOGY_GET_DEPARTMENT - Retrieves department details by ID. */
    @GetMapping("/api/v1/departments/{department_id}")
    public ResponseEntity<BaseResponse<DepartmentResponse>> getDepartment(
            @PathVariable("department_id") Long departmentId) {
        return ResponseEntity.ok(BaseResponse.success(departmentService.getDepartment(departmentId)));
    }

    /** TOPOLOGY_UPDATE_DEPARTMENT - Updates department details. */
    @PutMapping("/api/v1/departments/{department_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<DepartmentResponse>> updateDepartment(
            @PathVariable("department_id") Long departmentId,
            @Valid @RequestBody UpdateDepartmentRequest request) {
        return ResponseEntity.ok(BaseResponse.success(departmentService.updateDepartment(departmentId, request)));
    }

    /** TOPOLOGY_DELETE_DEPARTMENT - Deletes a department when no clinics are attached. */
    @DeleteMapping("/api/v1/departments/{department_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteDepartment(
            @PathVariable("department_id") Long departmentId) {
        departmentService.deleteDepartment(departmentId);
        return ResponseEntity.ok(BaseResponse.ok());
    }
}
