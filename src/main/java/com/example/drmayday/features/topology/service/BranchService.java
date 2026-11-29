package com.example.drmayday.features.topology.service;

import com.example.drmayday.features.topology.dto.BranchResponse;
import com.example.drmayday.features.topology.dto.CreateBranchRequest;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateBranchRequest;

/**
 * Branch management operations for the TOPOLOGY_CREATE_BRANCH, TOPOLOGY_LIST_BRANCHES,
 * TOPOLOGY_GET_BRANCH, TOPOLOGY_UPDATE_BRANCH, and TOPOLOGY_DELETE_BRANCH APIs.
 */
public interface BranchService {

    /** TOPOLOGY_CREATE_BRANCH - Adds a new branch to the system. */
    BranchResponse createBranch(CreateBranchRequest req);

    /** TOPOLOGY_LIST_BRANCHES - Retrieves filtered and paginated branches. */
    TopologyPageResponse<BranchResponse> getListBranches(
            Boolean active, String keyword, int page, int pageSize);

    /** TOPOLOGY_GET_BRANCH - Retrieves the details of a branch by ID. */
    BranchResponse getBranch(Long id);

    /** TOPOLOGY_UPDATE_BRANCH - Updates the details of an existing branch. */
    BranchResponse updateBranch(Long id, UpdateBranchRequest req);

    /** TOPOLOGY_DELETE_BRANCH - Deletes a branch with no employee or clinic references. */
    void deleteBranch(Long id);
}
