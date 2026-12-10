package com.example.drmayday.features.topology.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.ClinicRoom;
import com.example.drmayday.entity.Department;
import com.example.drmayday.features.topology.dto.ClinicResponse;
import com.example.drmayday.features.topology.dto.CreateClinicRequest;
import com.example.drmayday.features.topology.dto.UpdateClinicRequest;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.ClinicRoomRepository;
import com.example.drmayday.repository.DepartmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClinicServiceImplTest {

    private static final long BRANCH_ID = 7L;
    private static final long OTHER_BRANCH_ID = 8L;
    private static final long DEPARTMENT_ID = 15L;
    private static final long CLINIC_ID = 12L;

    @Mock
    private ClinicRoomRepository clinicRepository;
    @Mock
    private BranchRepository branchRepository;
    @Mock
    private DepartmentRepository departmentRepository;

    private ClinicServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ClinicServiceImpl(clinicRepository, branchRepository, departmentRepository);
    }

    private ClinicRoom clinic() {
        return new ClinicRoom(CLINIC_ID, BRANCH_ID, "Clinic A", null);
    }

    private Department department(long id, long branchId) {
        return Department.builder()
                .departmentId(id)
                .branchId(branchId)
                .name("Khoa Da liễu")
                .active(true)
                .build();
    }

    private static CreateClinicRequest createRequest(String name) {
        CreateClinicRequest request = new CreateClinicRequest();
        request.setClinicName(name);
        return request;
    }

    private static void assertError(ErrorCode expected, Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("TOPOLOGY_CREATE_CLINIC")
    class CreateClinic {
        @Test
        @DisplayName("[Happy Path] Branch exists and name is unique — creates clinic")
        void createClinic_validRequest_createsClinic() {
            when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.of(
                    com.example.drmayday.entity.Branch.builder().branchId(BRANCH_ID).build()));
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class))).thenAnswer(invocation -> {
                ClinicRoom saved = invocation.getArgument(0);
                saved.setClinicRoomId(CLINIC_ID);
                return saved;
            });

            ClinicResponse response = service.createClinic(BRANCH_ID, createRequest(" Clinic A "));

            assertThat(response.getClinicId()).isEqualTo(CLINIC_ID);
            assertThat(response.getBranchId()).isEqualTo(BRANCH_ID);
            assertThat(response.getClinicName()).isEqualTo("Clinic A");
        }

        @Test
        @DisplayName("[Unhappy Path] Branch does not exist — returns branch-not-found")
        void createClinic_missingBranch_returnsNotFound() {
            when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.BRANCH_NOT_FOUND,
                    () -> service.createClinic(BRANCH_ID, createRequest("Clinic A")));
            verify(clinicRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Same name already exists in branch — returns conflict")
        void createClinic_duplicateName_returnsConflict() {
            when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.of(
                    com.example.drmayday.entity.Branch.builder().branchId(BRANCH_ID).build()));
            when(clinicRepository.existsByBranchIdAndName(BRANCH_ID, "Clinic A")).thenReturn(true);

            assertError(ErrorCode.CLINIC_NAME_ALREADY_EXISTS,
                    () -> service.createClinic(BRANCH_ID, createRequest("Clinic A")));
        }

        @Test
        @DisplayName("[Exception Path] Database unique constraint races — maps to conflict")
        void createClinic_concurrentDuplicate_mapsToConflict() {
            when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.of(
                    com.example.drmayday.entity.Branch.builder().branchId(BRANCH_ID).build()));
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate",
                            new SQLException("duplicate key", "23505")));

            assertError(ErrorCode.CLINIC_NAME_ALREADY_EXISTS,
                    () -> service.createClinic(BRANCH_ID, createRequest("Clinic A")));
        }

        @Test
        @DisplayName("[Happy Path] Branch and same-branch department exist — links clinic to department")
        void createClinic_withDepartmentInSameBranch_linksDepartment() {
            when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.of(
                    com.example.drmayday.entity.Branch.builder().branchId(BRANCH_ID).build()));
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(department(DEPARTMENT_ID, BRANCH_ID)));
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class))).thenAnswer(invocation -> {
                ClinicRoom saved = invocation.getArgument(0);
                saved.setClinicRoomId(CLINIC_ID);
                return saved;
            });
            CreateClinicRequest request = createRequest("Clinic A");
            request.setDepartmentId(DEPARTMENT_ID);

            ClinicResponse response = service.createClinic(BRANCH_ID, request);

            assertThat(response.getDepartmentId()).isEqualTo(DEPARTMENT_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] Department belongs to a different branch — returns INVALID_PARAMETER_VALUE")
        void createClinic_departmentFromDifferentBranch_returnsBadRequest() {
            when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.of(
                    com.example.drmayday.entity.Branch.builder().branchId(BRANCH_ID).build()));
            when(departmentRepository.findById(DEPARTMENT_ID))
                    .thenReturn(Optional.of(department(DEPARTMENT_ID, OTHER_BRANCH_ID)));
            CreateClinicRequest request = createRequest("Clinic A");
            request.setDepartmentId(DEPARTMENT_ID);

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createClinic(BRANCH_ID, request));
            verify(clinicRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Department does not exist — returns RESOURCE_NOT_FOUND")
        void createClinic_missingDepartment_returnsNotFound() {
            when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.of(
                    com.example.drmayday.entity.Branch.builder().branchId(BRANCH_ID).build()));
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.empty());
            CreateClinicRequest request = createRequest("Clinic A");
            request.setDepartmentId(DEPARTMENT_ID);

            assertError(ErrorCode.RESOURCE_NOT_FOUND,
                    () -> service.createClinic(BRANCH_ID, request));
            verify(clinicRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Exception Path] Branch repository fails — propagates the original exception")
        void createClinic_repositoryFailure_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(branchRepository.findById(BRANCH_ID)).thenThrow(failure);

            assertThatThrownBy(() -> service.createClinic(BRANCH_ID, createRequest("Clinic A")))
                    .isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_LIST_CLINICS")
    class ListClinics {
        @Test
        @DisplayName("[Happy Path] Branch has clinics — returns ordered clinic list")
        void listClinics_existingBranch_returnsClinics() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(clinicRepository.findAllByBranchIdOrderByClinicRoomIdAsc(BRANCH_ID))
                    .thenReturn(List.of(clinic()));

            assertThat(service.listClinics(BRANCH_ID))
                    .extracting(clinic -> clinic.getClinicId())
                    .containsExactly(CLINIC_ID);
        }

        @Test
        @DisplayName("[Alternate Path] Branch has no clinics — returns empty list")
        void listClinics_emptyBranch_returnsEmptyList() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(clinicRepository.findAllByBranchIdOrderByClinicRoomIdAsc(BRANCH_ID)).thenReturn(List.of());

            assertThat(service.listClinics(BRANCH_ID)).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Branch does not exist — returns branch-not-found")
        void listClinics_missingBranch_returnsNotFound() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(false);

            assertError(ErrorCode.BRANCH_NOT_FOUND, () -> service.listClinics(BRANCH_ID));
        }

        @Test
        @DisplayName("[Exception Path] Branch repository fails — propagates the original exception")
        void listClinics_repositoryFailure_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(branchRepository.existsById(BRANCH_ID)).thenThrow(failure);

            assertThatThrownBy(() -> service.listClinics(BRANCH_ID)).isSameAs(failure);
        }

        @Test
        @DisplayName("[Happy Path] Branch and same-branch department filter — returns filtered clinics")
        void listClinics_withDepartmentFilter_returnsFilteredClinics() {
            ClinicRoom room = clinic();
            room.setDepartmentId(DEPARTMENT_ID);
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(department(DEPARTMENT_ID, BRANCH_ID)));
            when(clinicRepository.findAllByBranchIdAndDepartmentIdOrderByClinicRoomIdAsc(BRANCH_ID, DEPARTMENT_ID))
                    .thenReturn(List.of(room));

            List<ClinicResponse> result = service.listClinics(BRANCH_ID, DEPARTMENT_ID);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getDepartmentId()).isEqualTo(DEPARTMENT_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] Filter department belongs to another branch — returns INVALID_PARAMETER_VALUE")
        void listClinics_departmentFromOtherBranch_returnsBadRequest() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(departmentRepository.findById(DEPARTMENT_ID))
                    .thenReturn(Optional.of(department(DEPARTMENT_ID, OTHER_BRANCH_ID)));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.listClinics(BRANCH_ID, DEPARTMENT_ID));
        }

        @Test
        @DisplayName("[Happy Path] List clinics by department — returns clinics for department")
        void listClinicsByDepartment_validDepartment_returnsClinics() {
            ClinicRoom room = clinic();
            room.setDepartmentId(DEPARTMENT_ID);
            when(departmentRepository.existsById(DEPARTMENT_ID)).thenReturn(true);
            when(clinicRepository.findByDepartmentId(DEPARTMENT_ID)).thenReturn(List.of(room));

            List<ClinicResponse> result = service.listClinicsByDepartment(DEPARTMENT_ID);

            assertThat(result).extracting(ClinicResponse::getClinicId).containsExactly(CLINIC_ID);
            assertThat(result.get(0).getDepartmentId()).isEqualTo(DEPARTMENT_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] List clinics by missing department — returns RESOURCE_NOT_FOUND")
        void listClinicsByDepartment_missingDepartment_returnsNotFound() {
            when(departmentRepository.existsById(DEPARTMENT_ID)).thenReturn(false);

            assertError(ErrorCode.RESOURCE_NOT_FOUND, () -> service.listClinicsByDepartment(DEPARTMENT_ID));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_GET_CLINIC")
    class GetClinic {
        @Test
        @DisplayName("[Happy Path] Clinic exists — returns details")
        void getClinic_existingClinic_returnsDetails() {
            when(clinicRepository.findById(CLINIC_ID)).thenReturn(Optional.of(clinic()));

            assertThat(service.getClinic(CLINIC_ID).getClinicName()).isEqualTo("Clinic A");
        }

        @Test
        @DisplayName("[Unhappy Path] Clinic does not exist — returns clinic-not-found")
        void getClinic_missingClinic_returnsNotFound() {
            when(clinicRepository.findById(CLINIC_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.CLINIC_NOT_FOUND, () -> service.getClinic(CLINIC_ID));
        }

        @Test
        @DisplayName("[Exception Path] Clinic repository fails — propagates the original exception")
        void getClinic_repositoryFailure_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(clinicRepository.findById(CLINIC_ID)).thenThrow(failure);

            assertThatThrownBy(() -> service.getClinic(CLINIC_ID)).isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_UPDATE_CLINIC")
    class UpdateClinic {
        @Test
        @DisplayName("[Happy Path] New name is unique — updates clinic without changing its branch")
        void updateClinic_uniqueName_updatesClinic() {
            ClinicRoom clinic = clinic();
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic));
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));
            UpdateClinicRequest request = new UpdateClinicRequest();
            request.setClinicName("Clinic B");

            ClinicResponse result = service.updateClinic(CLINIC_ID, request);

            assertThat(result.getClinicName()).isEqualTo("Clinic B");
            assertThat(result.getBranchId()).isEqualTo(BRANCH_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] Name conflicts within branch — returns conflict")
        void updateClinic_duplicateName_returnsConflict() {
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic()));
            when(clinicRepository.existsByBranchIdAndNameAndClinicRoomIdNot(BRANCH_ID, "Clinic B", CLINIC_ID))
                    .thenReturn(true);
            UpdateClinicRequest request = new UpdateClinicRequest();
            request.setClinicName("Clinic B");

            assertError(ErrorCode.CLINIC_NAME_ALREADY_EXISTS,
                    () -> service.updateClinic(CLINIC_ID, request));
        }

        @Test
        @DisplayName("[Unhappy Path] Clinic does not exist — returns clinic-not-found")
        void updateClinic_missingClinic_returnsNotFound() {
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.CLINIC_NOT_FOUND,
                    () -> service.updateClinic(CLINIC_ID, new UpdateClinicRequest()));
        }

        @Test
        @DisplayName("[Happy Path] Omitted department_id preserves existing department link")
        void updateClinic_omittedDepartmentId_preservesExistingLink() {
            ClinicRoom clinic = clinic();
            clinic.setDepartmentId(DEPARTMENT_ID);
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic));
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));
            UpdateClinicRequest request = new UpdateClinicRequest();
            request.setClinicName("Clinic B");

            ClinicResponse result = service.updateClinic(CLINIC_ID, request);

            assertThat(result.getDepartmentId()).isEqualTo(DEPARTMENT_ID);
        }

        @Test
        @DisplayName("[Happy Path] Explicit null department_id unlinks clinic from department")
        void updateClinic_nullDepartmentIdProvided_clearsDepartmentLink() {
            ClinicRoom clinic = clinic();
            clinic.setDepartmentId(DEPARTMENT_ID);
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic));
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));
            UpdateClinicRequest request = new UpdateClinicRequest();
            request.setClinicName("Clinic B");
            request.setDepartmentId(null);

            ClinicResponse result = service.updateClinic(CLINIC_ID, request);

            assertThat(result.getDepartmentId()).isNull();
        }

        @Test
        @DisplayName("[Happy Path] Valid department_id in same branch updates clinic department")
        void updateClinic_sameBranchDepartment_updatesDepartmentLink() {
            ClinicRoom clinic = clinic();
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic));
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(department(DEPARTMENT_ID, BRANCH_ID)));
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));
            UpdateClinicRequest request = new UpdateClinicRequest();
            request.setClinicName("Clinic A");
            request.setDepartmentId(DEPARTMENT_ID);

            ClinicResponse result = service.updateClinic(CLINIC_ID, request);

            assertThat(result.getDepartmentId()).isEqualTo(DEPARTMENT_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] Update with department from another branch — returns INVALID_PARAMETER_VALUE")
        void updateClinic_otherBranchDepartment_returnsBadRequest() {
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic()));
            when(departmentRepository.findById(DEPARTMENT_ID))
                    .thenReturn(Optional.of(department(DEPARTMENT_ID, OTHER_BRANCH_ID)));
            UpdateClinicRequest request = new UpdateClinicRequest();
            request.setClinicName("Clinic A");
            request.setDepartmentId(DEPARTMENT_ID);

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.updateClinic(CLINIC_ID, request));
            verify(clinicRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Exception Path] Clinic repository fails to save — propagates the original exception")
        void updateClinic_repositoryFailure_propagatesException() {
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic()));
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(clinicRepository.saveAndFlush(any(ClinicRoom.class))).thenThrow(failure);
            UpdateClinicRequest request = new UpdateClinicRequest();
            request.setClinicName("Clinic B");

            assertThatThrownBy(() -> service.updateClinic(CLINIC_ID, request)).isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_DELETE_CLINIC")
    class DeleteClinic {
        @Test
        @DisplayName("[Happy Path] No exam references — deletes clinic")
        void deleteClinic_unusedClinic_deletesClinic() {
            ClinicRoom clinic = clinic();
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic));

            service.deleteClinic(CLINIC_ID);

            verify(clinicRepository).delete(clinic);
            verify(clinicRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Exam session references clinic — returns conflict")
        void deleteClinic_hasExamSession_returnsConflict() {
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic()));
            when(clinicRepository.hasPhienKham(CLINIC_ID)).thenReturn(true);

            assertError(ErrorCode.CLINIC_HAS_EXAM_SESSIONS, () -> service.deleteClinic(CLINIC_ID));
            verify(clinicRepository, never()).delete(any(ClinicRoom.class));
        }

        @Test
        @DisplayName("[Exception Path] Database fails during delete — propagates the original exception")
        void deleteClinic_repositoryFailure_propagatesException() {
            when(clinicRepository.findByIdForUpdate(CLINIC_ID)).thenReturn(Optional.of(clinic()));
            IllegalStateException failure = new IllegalStateException("database unavailable");
            org.mockito.Mockito.doThrow(failure).when(clinicRepository).flush();

            assertThatThrownBy(() -> service.deleteClinic(CLINIC_ID)).isSameAs(failure);
        }
    }
}
