package com.example.drmayday.features.topology.service;

import com.example.drmayday.features.topology.dto.CreateDepartmentRequest;
import com.example.drmayday.features.topology.dto.DepartmentResponse;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateDepartmentRequest;

/**
 * Department management operations for topology APIs.
 */
public interface DepartmentService {

    /** Creates a new department under an existing branch. */
    DepartmentResponse createDepartment(Long branchId, CreateDepartmentRequest req);

    /** Retrieves filtered and paginated departments for a branch. */
    TopologyPageResponse<DepartmentResponse> listDepartments(
            Long branchId, Boolean active, String keyword, int page, int pageSize);

    /** Retrieves department details by ID. */
    DepartmentResponse getDepartment(Long departmentId);

    /** Updates an existing department. */
    DepartmentResponse updateDepartment(Long departmentId, UpdateDepartmentRequest req);

    /** Deletes a department with no attached clinic rooms. */
    void deleteDepartment(Long departmentId);
}
