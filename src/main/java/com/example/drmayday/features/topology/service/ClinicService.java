package com.example.drmayday.features.topology.service;

import com.example.drmayday.features.topology.dto.ClinicResponse;
import com.example.drmayday.features.topology.dto.CreateClinicRequest;
import com.example.drmayday.features.topology.dto.UpdateClinicRequest;

import java.util.List;

public interface ClinicService {

    /** TOPOLOGY_CREATE_CLINIC - Creates a clinic under an existing branch. */
    ClinicResponse createClinic(Long branchId, CreateClinicRequest request);

    /** TOPOLOGY_LIST_CLINICS - Lists clinics in a branch ordered by clinic ID. */
    List<ClinicResponse> listClinics(Long branchId);

    /** TOPOLOGY_LIST_CLINICS - Lists clinics in a branch filtered by optional department ID. */
    List<ClinicResponse> listClinics(Long branchId, Long departmentId);

    /** TOPOLOGY_LIST_CLINICS_BY_DEPARTMENT - Lists clinics attached to a department. */
    List<ClinicResponse> listClinicsByDepartment(Long departmentId);

    /** TOPOLOGY_GET_CLINIC - Retrieves clinic details by ID. */
    ClinicResponse getClinic(Long clinicId);

    /** TOPOLOGY_UPDATE_CLINIC - Updates only a clinic's name. */
    ClinicResponse updateClinic(Long clinicId, UpdateClinicRequest request);

    /** TOPOLOGY_DELETE_CLINIC - Deletes a clinic with no exam-session references. */
    void deleteClinic(Long clinicId);
}
