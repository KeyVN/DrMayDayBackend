package com.example.drmayday.features.topology.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.ClinicRoom;
import com.example.drmayday.entity.Department;
import com.example.drmayday.features.topology.dto.ClinicResponse;
import com.example.drmayday.features.topology.dto.CreateClinicRequest;
import com.example.drmayday.features.topology.dto.UpdateClinicRequest;
import com.example.drmayday.features.topology.service.ClinicService;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.ClinicRoomRepository;
import com.example.drmayday.repository.DepartmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClinicServiceImpl implements ClinicService {

    private static final Logger log = LoggerFactory.getLogger(ClinicServiceImpl.class);

    private final ClinicRoomRepository clinicRoomRepository;
    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;

    public ClinicServiceImpl(
            ClinicRoomRepository clinicRoomRepository,
            BranchRepository branchRepository,
            DepartmentRepository departmentRepository) {
        this.clinicRoomRepository = clinicRoomRepository;
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
    }

    /** TOPOLOGY_CREATE_CLINIC - Adds a clinic under an existing branch. */
    @Override
    @Transactional
    public ClinicResponse createClinic(Long branchId, CreateClinicRequest request) {
        branchRepository.findById(branchId)
                .orElseThrow(() -> new AppException(ErrorCode.BRANCH_NOT_FOUND));
        String clinicName = requireClinicName(request.getClinicName());
        if (clinicRoomRepository.existsByBranchIdAndName(branchId, clinicName)) {
            throw new AppException(ErrorCode.CLINIC_NAME_ALREADY_EXISTS);
        }
        validateDepartmentInBranch(branchId, request.getDepartmentId());

        ClinicRoom clinic = ClinicRoom.builder()
                .branchId(branchId)
                .departmentId(request.getDepartmentId())
                .name(clinicName)
                .build();
        return ClinicResponse.from(saveClinic(clinic));
    }

    /** TOPOLOGY_LIST_CLINICS - Lists clinics in a branch ordered by clinic ID. */
    @Override
    @Transactional(readOnly = true)
    public List<ClinicResponse> listClinics(Long branchId) {
        if (!branchRepository.existsById(branchId)) {
            throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
        }
        return clinicRoomRepository.findAllByBranchIdOrderByClinicRoomIdAsc(branchId).stream()
                .map(ClinicResponse::from)
                .toList();
    }

    /** TOPOLOGY_LIST_CLINICS - Lists clinics in a branch optionally filtered by department ID. */
    @Override
    @Transactional(readOnly = true)
    public List<ClinicResponse> listClinics(Long branchId, Long departmentId) {
        if (departmentId == null) {
            return listClinics(branchId);
        }
        if (!branchRepository.existsById(branchId)) {
            throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
        }
        validateDepartmentInBranch(branchId, departmentId);
        return clinicRoomRepository.findAllByBranchIdAndDepartmentIdOrderByClinicRoomIdAsc(branchId, departmentId)
                .stream()
                .map(ClinicResponse::from)
                .toList();
    }

    /** TOPOLOGY_LIST_CLINICS_BY_DEPARTMENT - Lists clinics attached to a department. */
    @Override
    @Transactional(readOnly = true)
    public List<ClinicResponse> listClinicsByDepartment(Long departmentId) {
        if (!departmentRepository.existsById(departmentId)) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoa");
        }
        return clinicRoomRepository.findByDepartmentId(departmentId).stream()
                .map(ClinicResponse::from)
                .toList();
    }

    /** TOPOLOGY_GET_CLINIC - Retrieves clinic details by ID. */
    @Override
    @Transactional(readOnly = true)
    public ClinicResponse getClinic(Long clinicId) {
        return ClinicResponse.from(findClinic(clinicId));
    }

    /** TOPOLOGY_UPDATE_CLINIC - Updates a clinic's name and optional department link. */
    @Override
    @Transactional
    public ClinicResponse updateClinic(Long clinicId, UpdateClinicRequest request) {
        log.info("Admin updates clinic: id={}", clinicId);
        ClinicRoom clinic = clinicRoomRepository.findByIdForUpdate(clinicId)
                .orElseThrow(() -> new AppException(ErrorCode.CLINIC_NOT_FOUND));
        String clinicName = requireClinicName(request.getClinicName());

        if (!clinicName.equals(clinic.getName())
                && clinicRoomRepository.existsByBranchIdAndNameAndClinicRoomIdNot(
                        clinic.getBranchId(), clinicName, clinic.getClinicRoomId())) {
            throw new AppException(ErrorCode.CLINIC_NAME_ALREADY_EXISTS);
        }
        if (request.isDepartmentIdProvided()) {
            validateDepartmentInBranch(clinic.getBranchId(), request.getDepartmentId());
            clinic.setDepartmentId(request.getDepartmentId());
        }

        clinic.setName(clinicName);
        return ClinicResponse.from(saveClinic(clinic));
    }

    /** TOPOLOGY_DELETE_CLINIC - Deletes a clinic with no exam-session references. */
    @Override
    @Transactional
    public void deleteClinic(Long clinicId) {
        ClinicRoom clinic = clinicRoomRepository.findByIdForUpdate(clinicId)
                .orElseThrow(() -> new AppException(ErrorCode.CLINIC_NOT_FOUND));
        if (clinicRoomRepository.hasPhienKham(clinic.getClinicRoomId())) {
            throw new AppException(ErrorCode.CLINIC_HAS_EXAM_SESSIONS);
        }

        try {
            clinicRoomRepository.delete(clinic);
            clinicRoomRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (FacilitySqlErrors.isForeignKeyViolation(ex)) {
                throw new AppException(ErrorCode.CLINIC_HAS_EXAM_SESSIONS);
            }
            throw ex;
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new AppException(ErrorCode.CLINIC_NOT_FOUND);
        }
    }

    private void validateDepartmentInBranch(Long branchId, Long departmentId) {
        if (departmentId == null) {
            return;
        }
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoa"));
        if (!branchId.equals(department.getBranchId())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Khoa không thuộc chi nhánh của phòng khám");
        }
    }

    private ClinicRoom findClinic(Long clinicId) {
        return clinicRoomRepository.findById(clinicId)
                .orElseThrow(() -> new AppException(ErrorCode.CLINIC_NOT_FOUND));
    }

    private ClinicRoom saveClinic(ClinicRoom clinic) {
        try {
            return clinicRoomRepository.saveAndFlush(clinic);
        } catch (DataIntegrityViolationException ex) {
            if (FacilitySqlErrors.isUniqueViolation(ex)) {
                throw new AppException(ErrorCode.CLINIC_NAME_ALREADY_EXISTS);
            }
            if (FacilitySqlErrors.isForeignKeyViolation(ex)) {
                String msg = ex.getMostSpecificCause() != null && ex.getMostSpecificCause().getMessage() != null
                        ? ex.getMostSpecificCause().getMessage().toLowerCase(java.util.Locale.ROOT)
                        : "";
                if (clinic.getDepartmentId() != null && (msg.contains("ma_khoa") || msg.contains("khoa"))) {
                    throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoa");
                }
                throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
            }
            throw ex;
        }
    }

    private String requireClinicName(String clinicName) {
        if (clinicName == null || clinicName.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        return clinicName.trim();
    }
}
