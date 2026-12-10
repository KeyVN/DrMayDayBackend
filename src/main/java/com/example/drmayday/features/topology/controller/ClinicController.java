package com.example.drmayday.features.topology.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.topology.dto.ClinicResponse;
import com.example.drmayday.features.topology.dto.CreateClinicRequest;
import com.example.drmayday.features.topology.dto.UpdateClinicRequest;
import com.example.drmayday.features.topology.service.ClinicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class ClinicController {

    private final ClinicService clinicService;

    public ClinicController(ClinicService clinicService) {
        this.clinicService = clinicService;
    }

    /** TOPOLOGY_CREATE_CLINIC - Creates a clinic under an existing branch. */
    @PostMapping("/api/v1/branches/{branch_id}/clinics")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<ClinicResponse>> createClinic(
            @PathVariable("branch_id") Long branchId,
            @Valid @RequestBody CreateClinicRequest request) {
        ClinicResponse response = clinicService.createClinic(branchId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.created(response));
    }

    /** TOPOLOGY_LIST_CLINICS - Lists clinics in a branch ordered by clinic ID, optionally filtered by department. */
    @GetMapping("/api/v1/branches/{branch_id}/clinics")
    public ResponseEntity<BaseResponse<List<ClinicResponse>>> listClinics(
            @PathVariable("branch_id") Long branchId,
            @RequestParam(name = "department_id", required = false) Long departmentId) {
        List<ClinicResponse> response = departmentId == null
                ? clinicService.listClinics(branchId)
                : clinicService.listClinics(branchId, departmentId);
        return ResponseEntity.ok(BaseResponse.success(response));
    }

    /** TOPOLOGY_LIST_CLINICS_BY_DEPARTMENT - Lists clinics attached to a department. */
    @GetMapping("/api/v1/departments/{department_id}/clinics")
    public ResponseEntity<BaseResponse<List<ClinicResponse>>> listClinicsByDepartment(
            @PathVariable("department_id") Long departmentId) {
        return ResponseEntity.ok(BaseResponse.success(clinicService.listClinicsByDepartment(departmentId)));
    }

    /** TOPOLOGY_GET_CLINIC - Retrieves clinic details by ID. */
    @GetMapping("/api/v1/clinics/{clinic_id}")
    public ResponseEntity<BaseResponse<ClinicResponse>> getClinic(
            @PathVariable("clinic_id") Long clinicId) {
        return ResponseEntity.ok(BaseResponse.success(clinicService.getClinic(clinicId)));
    }

    /** TOPOLOGY_UPDATE_CLINIC - Updates a clinic's name. */
    @PutMapping("/api/v1/clinics/{clinic_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<ClinicResponse>> updateClinic(
            @PathVariable("clinic_id") Long clinicId,
            @Valid @RequestBody UpdateClinicRequest request) {
        return ResponseEntity.ok(BaseResponse.success(clinicService.updateClinic(clinicId, request)));
    }

    /** TOPOLOGY_DELETE_CLINIC - Deletes a clinic when no exam session references it. */
    @DeleteMapping("/api/v1/clinics/{clinic_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteClinic(
            @PathVariable("clinic_id") Long clinicId) {
        clinicService.deleteClinic(clinicId);
        return ResponseEntity.ok(BaseResponse.ok());
    }
}
