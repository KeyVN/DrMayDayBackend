package com.example.drmayday.features.topology.service;

import java.util.List;

import com.example.drmayday.features.topology.dto.BranchResponse;
import com.example.drmayday.features.topology.dto.CreateBranchRequest;
import com.example.drmayday.features.topology.dto.EditBranchRequest;

/**
 * Branch management operations for TOPOLOGY_SET_BRANCH, TOPOLOGY_GET_LIST_BRANCHES,
 * TOPOLOGY_GET_BRANCH_DETAIL, TOPOLOGY_EDIT_BRANCH, and TOPOLOGY_DELETE_BRANCH.
 */
public interface BranchService {

    /**
     * TOPOLOGY_SET_BRANCH - Adds a new medical branch to the system.
     */
    BranchResponse createBranch(CreateBranchRequest req);

    /**
     * TOPOLOGY_GET_LIST_BRANCHES - Retrieves all medical branches.
     */
    List<BranchResponse> getListBranches();

    /**
     * TOPOLOGY_GET_BRANCH_DETAIL - Retrieves the details of a branch by ID.
     */
    BranchResponse getBranchDetails(String id);

    /**
     * TOPOLOGY_EDIT_BRANCH - Updates the details of an existing branch.
     */
    BranchResponse editBranch(String id, EditBranchRequest req);

    /**
     * TOPOLOGY_DELETE_BRANCH - Deletes a branch if it has no dependent resources.
     */
    void deleteBranch(String id);
}
