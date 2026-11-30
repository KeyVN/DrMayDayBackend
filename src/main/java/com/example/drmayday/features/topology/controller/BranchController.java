package com.example.drmayday.features.topology.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.topology.dto.BranchResponse;
import com.example.drmayday.features.topology.dto.CreateBranchRequest;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateBranchRequest;
import com.example.drmayday.features.topology.service.BranchService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Controller for branch management (Topology module).
 * Handles the five topology branch APIs.
 */
@RestController
@RequestMapping("/api/v1/branches")
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    /**
     * TOPOLOGY_CREATE_BRANCH - Adds a new branch to the system.
     *
     * @param req New branch data
     * @return The created branch
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<BranchResponse>> createBranch(@Valid @RequestBody CreateBranchRequest req) {
        BranchResponse response = branchService.createBranch(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response));
    }

    /**
     * TOPOLOGY_LIST_BRANCHES - Retrieves filtered and paginated branches.
     *
     * @return The paginated list of branches
     */
    @GetMapping
    public ResponseEntity<BaseResponse<TopologyPageResponse<BranchResponse>>> getListBranches(
            @RequestParam(name = "is_active", required = false) Boolean active,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        return ResponseEntity.ok(BaseResponse.success(
                branchService.getListBranches(active, keyword, page, pageSize)));
    }

    /**
     * TOPOLOGY_GET_BRANCH - Retrieves the details of a branch by ID.
     *
     * @param branchId Branch ID
     * @return Branch details
     */
    @GetMapping("/{branch_id}")
    public ResponseEntity<BaseResponse<BranchResponse>> getBranch(
            @PathVariable("branch_id") Long branchId) {
        return ResponseEntity.ok(BaseResponse.success(branchService.getBranch(branchId)));
    }

    /**
     * TOPOLOGY_UPDATE_BRANCH - Updates the details of an existing branch.
     *
     * @param branchId ID of the branch to update
     * @param req Updated branch data
     * @return The updated branch
     */
    @PutMapping("/{branch_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<BranchResponse>> updateBranch(
            @PathVariable("branch_id") Long branchId,
            @Valid @RequestBody UpdateBranchRequest req) {
        return ResponseEntity.ok(BaseResponse.success(branchService.updateBranch(branchId, req)));
    }

    /**
     * TOPOLOGY_DELETE_BRANCH - Deletes a branch with no employee or clinic references.
     *
     * @param branchId ID of the branch to delete
     * @return A success response with no data
     */
    @DeleteMapping("/{branch_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteBranch(
            @PathVariable("branch_id") Long branchId) {
        branchService.deleteBranch(branchId);
        return ResponseEntity.ok(BaseResponse.ok());
    }
}
