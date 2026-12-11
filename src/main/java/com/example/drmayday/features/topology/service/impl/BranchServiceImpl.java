package com.example.drmayday.features.topology.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Branch;
import com.example.drmayday.features.topology.dto.BranchResponse;
import com.example.drmayday.features.topology.dto.CreateBranchRequest;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateBranchRequest;
import com.example.drmayday.features.topology.service.BranchService;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.ClinicRoomRepository;
import com.example.drmayday.repository.DepartmentRepository;
import com.example.drmayday.repository.EmployeeRepository;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BranchServiceImpl implements BranchService {

    private static final Logger log = LoggerFactory.getLogger(BranchServiceImpl.class);

    private final BranchRepository branchRepository;
    private final ClinicRoomRepository clinicRoomRepository;
    private final EmployeeRepository employeeRepository;
    private final @Nullable DepartmentRepository departmentRepository;

    public BranchServiceImpl(BranchRepository branchRepository,
                             ClinicRoomRepository clinicRoomRepository,
                             EmployeeRepository employeeRepository) {
        this(branchRepository, clinicRoomRepository, employeeRepository, null);
    }

    @Autowired
    public BranchServiceImpl(BranchRepository branchRepository,
                             ClinicRoomRepository clinicRoomRepository,
                             EmployeeRepository employeeRepository,
                             @Nullable DepartmentRepository departmentRepository) {
        this.branchRepository = branchRepository;
        this.clinicRoomRepository = clinicRoomRepository;
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
    }

    /**
     * TOPOLOGY_CREATE_BRANCH - Adds a new branch to the system.
     */
    @Override
    @Transactional
    public BranchResponse createBranch(CreateBranchRequest req) {
        log.info("Admin creates a new branch");
        Branch branch = Branch.builder()
                .name(req.getBranchName().trim())
                .address(req.getAddress().trim())
                .phoneNumber(normalizePhone(req.getPhoneNumber()))
                .active(req.getActive() == null || req.getActive())
                .build();
        return BranchResponse.from(branchRepository.saveAndFlush(branch));
    }

    /**
     * TOPOLOGY_LIST_BRANCHES - Retrieves filtered and paginated branches.
     */
    @Override
    @Transactional(readOnly = true)
    public TopologyPageResponse<BranchResponse> getListBranches(
            Boolean active, String keyword, int page, int pageSize) {
        Pageable pageable = pageable(page, pageSize);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<BranchResponse> branches = branchRepository
                .searchBranches(active, normalizedKeyword, pageable)
                .map(BranchResponse::from);
        return new TopologyPageResponse<>(branches.getContent(), page, pageSize,
                branches.getTotalElements(), branches.getTotalPages());
    }

    /**
     * TOPOLOGY_GET_BRANCH - Retrieves the details of a branch by ID.
     */
    @Override
    @Transactional(readOnly = true)
    public BranchResponse getBranch(Long id) {
        return BranchResponse.from(findBranch(id));
    }

    /**
     * TOPOLOGY_UPDATE_BRANCH - Updates the details of an existing branch.
     */
    @Override
    @Transactional
    public BranchResponse updateBranch(Long id, UpdateBranchRequest req) {
        log.info("Admin updates branch: id={}", id);
        Branch branch = findBranch(id);

        if (req.getBranchName() != null) {
            if (req.getBranchName().isBlank()) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
            }
            branch.setName(req.getBranchName().trim());
        }
        if (req.getAddress() != null) {
            if (req.getAddress().isBlank()) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
            }
            branch.setAddress(req.getAddress().trim());
        }
        if (req.isPhoneNumberProvided()) {
            branch.setPhoneNumber(normalizePhone(req.getPhoneNumber()));
        }
        if (req.getActive() != null) {
            branch.setActive(req.getActive());
        }
        if (req.getBranchName() == null && req.getAddress() == null
                && !req.isPhoneNumberProvided() && req.getActive() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        return BranchResponse.from(branchRepository.saveAndFlush(branch));
    }

    /**
     * TOPOLOGY_DELETE_BRANCH - Deletes a branch with no employee or clinic references.
     */
    @Override
    @Transactional
    public void deleteBranch(Long id) {
        log.info("Admin deletes branch: id={}", id);
        Branch branch = findBranch(id);
        Long branchId = branch.getBranchId();

        if (clinicRoomRepository.existsByBranchId(branchId)
                || employeeRepository.existsByBranchId(branchId)
                || (departmentRepository != null && departmentRepository.existsByBranchId(branchId))) {
            throw new AppException(ErrorCode.BRANCH_HAS_DEPENDENCIES);
        }

        try {
            branchRepository.delete(branch);
            branchRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (FacilitySqlErrors.isForeignKeyViolation(ex)) {
                throw new AppException(ErrorCode.BRANCH_HAS_DEPENDENCIES);
            }
            throw ex;
        } catch (ObjectOptimisticLockingFailureException ex) {
            // Another admin already deleted the branch, so the DELETE statement found no row.
            throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
        }
    }

    private Branch findBranch(Long id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.BRANCH_NOT_FOUND));
    }

    private Pageable pageable(int page, int pageSize) {
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        return PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.ASC, "branchId"));
    }

    private String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String trimmed = phone.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
