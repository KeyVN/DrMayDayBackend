package com.example.drmayday.features.topology.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Department;
import com.example.drmayday.features.topology.dto.CreateDepartmentRequest;
import com.example.drmayday.features.topology.dto.DepartmentResponse;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateDepartmentRequest;
import com.example.drmayday.features.topology.service.DepartmentService;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.ClinicRoomRepository;
import com.example.drmayday.repository.DepartmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepartmentServiceImpl implements DepartmentService {

    private static final Logger log = LoggerFactory.getLogger(DepartmentServiceImpl.class);

    private final DepartmentRepository departmentRepository;
    private final BranchRepository branchRepository;
    private final ClinicRoomRepository clinicRoomRepository;

    public DepartmentServiceImpl(
            DepartmentRepository departmentRepository,
            BranchRepository branchRepository,
            ClinicRoomRepository clinicRoomRepository) {
        this.departmentRepository = departmentRepository;
        this.branchRepository = branchRepository;
        this.clinicRoomRepository = clinicRoomRepository;
    }

    @Override
    @Transactional
    public DepartmentResponse createDepartment(Long branchId, CreateDepartmentRequest req) {
        log.info("Admin creates a new department under branch: branchId={}", branchId);
        if (!branchRepository.existsById(branchId)) {
            throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
        }
        String name = requireDepartmentName(req.getName());
        if (departmentRepository.existsByBranchIdAndNameIgnoreCase(branchId, name)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Tên khoa đã tồn tại trong chi nhánh này");
        }
        Department department = Department.builder()
                .branchId(branchId)
                .name(name)
                .description(normalizeDescription(req.getDescription()))
                .active(req.getActive() == null || req.getActive())
                .build();

        return DepartmentResponse.from(saveDepartment(department));
    }

    @Override
    @Transactional(readOnly = true)
    public TopologyPageResponse<DepartmentResponse> listDepartments(
            Long branchId, Boolean active, String keyword, int page, int pageSize) {
        Pageable pageable = pageable(page, pageSize);
        if (!branchRepository.existsById(branchId)) {
            throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
        }
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<DepartmentResponse> departments = departmentRepository
                .searchDepartments(branchId, active, normalizedKeyword, pageable)
                .map(DepartmentResponse::from);
        return new TopologyPageResponse<>(
                departments.getContent(),
                page,
                pageSize,
                departments.getTotalElements(),
                departments.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public DepartmentResponse getDepartment(Long departmentId) {
        return DepartmentResponse.from(findDepartment(departmentId));
    }

    @Override
    @Transactional
    public DepartmentResponse updateDepartment(Long departmentId, UpdateDepartmentRequest req) {
        log.info("Admin updates department: id={}", departmentId);
        Department department = findDepartment(departmentId);

        if (req.getName() != null) {
            if (req.getName().isBlank()) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
            }
            String trimmedName = req.getName().trim();
            if (departmentRepository.existsByBranchIdAndNameIgnoreCaseAndDepartmentIdNot(
                    department.getBranchId(), trimmedName, departmentId)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT, "Tên khoa đã tồn tại trong chi nhánh này");
            }
            department.setName(trimmedName);
        }
        if (req.isDescriptionProvided()) {
            department.setDescription(normalizeDescription(req.getDescription()));
        }
        if (req.getActive() != null) {
            department.setActive(req.getActive());
        }
        if (req.getName() == null && !req.isDescriptionProvided() && req.getActive() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        return DepartmentResponse.from(saveDepartment(department));
    }

    @Override
    @Transactional
    public void deleteDepartment(Long departmentId) {
        log.info("Admin deletes department: id={}", departmentId);
        Department department = findDepartment(departmentId);
        if (clinicRoomRepository.existsByDepartmentId(departmentId)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Khoa vẫn còn phòng khám trực thuộc");
        }

        try {
            departmentRepository.delete(department);
            departmentRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (FacilitySqlErrors.isForeignKeyViolation(ex)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT, "Khoa vẫn còn phòng khám trực thuộc");
            }
            throw ex;
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoa");
        }
    }

    private Department findDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoa"));
    }

    private Department saveDepartment(Department department) {
        try {
            return departmentRepository.saveAndFlush(department);
        } catch (DataIntegrityViolationException ex) {
            if (FacilitySqlErrors.isForeignKeyViolation(ex)) {
                throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
            }
            if (FacilitySqlErrors.isUniqueViolation(ex)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT, "Tên khoa đã tồn tại trong chi nhánh này");
            }
            throw ex;
        }
    }

    private Pageable pageable(int page, int pageSize) {
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        return PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.ASC, "departmentId"));
    }

    private String requireDepartmentName(String name) {
        if (name == null || name.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        return name.trim();
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
