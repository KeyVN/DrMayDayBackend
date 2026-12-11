package com.example.drmayday.features.topology.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Branch;
import com.example.drmayday.entity.Department;
import com.example.drmayday.features.topology.dto.CreateDepartmentRequest;
import com.example.drmayday.features.topology.dto.DepartmentResponse;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateDepartmentRequest;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.ClinicRoomRepository;
import com.example.drmayday.repository.DepartmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceImplTest {

    private static final long BRANCH_ID = 7L;
    private static final long DEPARTMENT_ID = 15L;
    private static final OffsetDateTime TIMESTAMP = OffsetDateTime.parse("2026-12-10T01:00:00Z");

    @Mock
    private DepartmentRepository departmentRepository;
    @Mock
    private BranchRepository branchRepository;
    @Mock
    private ClinicRoomRepository clinicRoomRepository;

    private DepartmentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DepartmentServiceImpl(departmentRepository, branchRepository, clinicRoomRepository);
    }

    private Department department(long id) {
        return Department.builder()
                .departmentId(id)
                .branchId(BRANCH_ID)
                .name("Khoa Da liễu")
                .description("Khám và điều trị da liễu")
                .active(true)
                .createdAt(TIMESTAMP)
                .updatedAt(TIMESTAMP)
                .build();
    }

    private static CreateDepartmentRequest createRequest() {
        CreateDepartmentRequest req = new CreateDepartmentRequest();
        req.setName("  Khoa Da liễu  ");
        req.setDescription("  Khám và điều trị da liễu  ");
        return req;
    }

    private static void assertError(ErrorCode expected, Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("TOPOLOGY_CREATE_DEPARTMENT")
    class CreateDepartment {

        @Test
        @DisplayName("[Happy Path] Branch exists — creates department with normalized values")
        void createDepartment_validRequest_persistsDepartment() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(departmentRepository.saveAndFlush(any(Department.class))).thenAnswer(inv -> {
                Department saved = inv.getArgument(0);
                saved.setDepartmentId(DEPARTMENT_ID);
                saved.setCreatedAt(TIMESTAMP);
                saved.setUpdatedAt(TIMESTAMP);
                return saved;
            });

            DepartmentResponse response = service.createDepartment(BRANCH_ID, createRequest());

            ArgumentCaptor<Department> captor = ArgumentCaptor.forClass(Department.class);
            verify(departmentRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getBranchId()).isEqualTo(BRANCH_ID);
            assertThat(captor.getValue().getName()).isEqualTo("Khoa Da liễu");
            assertThat(captor.getValue().getDescription()).isEqualTo("Khám và điều trị da liễu");
            assertThat(captor.getValue().getActive()).isTrue();
            assertThat(response.getDepartmentId()).isEqualTo(DEPARTMENT_ID);
            assertThat(response.getCreatedAt()).isEqualTo(TIMESTAMP);
        }

        @Test
        @DisplayName("[Alternate Path] Blank description and active=false — normalizes description to null")
        void createDepartment_blankDescriptionInactive_persistsNormalizedValues() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(departmentRepository.saveAndFlush(any(Department.class))).thenAnswer(inv -> inv.getArgument(0));
            CreateDepartmentRequest req = createRequest();
            req.setDescription("   ");
            req.setActive(false);

            service.createDepartment(BRANCH_ID, req);

            ArgumentCaptor<Department> captor = ArgumentCaptor.forClass(Department.class);
            verify(departmentRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getDescription()).isNull();
            assertThat(captor.getValue().getActive()).isFalse();
        }

        @Test
        @DisplayName("[Unhappy Path] Branch not found — returns BRANCH_NOT_FOUND")
        void createDepartment_missingBranch_returnsNotFound() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(false);

            assertError(ErrorCode.BRANCH_NOT_FOUND, () -> service.createDepartment(BRANCH_ID, createRequest()));
            verify(departmentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Blank name — returns MISSING_REQUIRED_PARAMETER")
        void createDepartment_blankName_returnsBadRequest() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            CreateDepartmentRequest req = createRequest();
            req.setName("   ");

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.createDepartment(BRANCH_ID, req));
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate department name in same branch — returns conflict")
        void createDepartment_duplicateNameInSameBranch_throwsConflict() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(departmentRepository.existsByBranchIdAndNameIgnoreCase(BRANCH_ID, "Khoa Da liễu"))
                    .thenReturn(true);

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.createDepartment(BRANCH_ID, createRequest()));
            verify(departmentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Exception Path] Foreign key violation on branch — maps to BRANCH_NOT_FOUND")
        void createDepartment_fkViolation_mapsToBranchNotFound() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(departmentRepository.saveAndFlush(any(Department.class)))
                    .thenThrow(new DataIntegrityViolationException("fk", new SQLException("fk", "23503")));

            assertError(ErrorCode.BRANCH_NOT_FOUND, () -> service.createDepartment(BRANCH_ID, createRequest()));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_LIST_DEPARTMENTS")
    class ListDepartments {

        @Test
        @DisplayName("[Happy Path] Branch exists — returns paginated departments")
        void listDepartments_validFilters_returnsPage() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(departmentRepository.searchDepartments(
                    BRANCH_ID, true, "da liễu", PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "departmentId"))))
                    .thenReturn(new PageImpl<>(List.of(department(DEPARTMENT_ID)), PageRequest.of(0, 10), 1));

            TopologyPageResponse<DepartmentResponse> page = service.listDepartments(BRANCH_ID, true, " da liễu ", 1, 10);

            assertThat(page.items()).hasSize(1);
            assertThat(page.items().get(0).getDepartmentId()).isEqualTo(DEPARTMENT_ID);
            assertThat(page.page()).isEqualTo(1);
            assertThat(page.pageSize()).isEqualTo(10);
            assertThat(page.totalItems()).isEqualTo(1);
            assertThat(page.totalPages()).isEqualTo(1);
        }

        @Test
        @DisplayName("[Unhappy Path] Branch not found — returns BRANCH_NOT_FOUND")
        void listDepartments_missingBranch_returnsNotFound() {
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(false);

            assertError(ErrorCode.BRANCH_NOT_FOUND, () -> service.listDepartments(BRANCH_ID, null, null, 1, 20));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid pagination — returns INVALID_PARAMETER_VALUE")
        void listDepartments_invalidPageSize_returnsBadRequest() {
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.listDepartments(BRANCH_ID, null, null, 1, 101));
            verify(departmentRepository, never()).searchDepartments(any(), any(), any(), any());
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_GET_DEPARTMENT")
    class GetDepartment {

        @Test
        @DisplayName("[Happy Path] Department exists — returns details")
        void getDepartment_existing_returnsDetails() {
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(department(DEPARTMENT_ID)));

            DepartmentResponse response = service.getDepartment(DEPARTMENT_ID);

            assertThat(response.getDepartmentId()).isEqualTo(DEPARTMENT_ID);
            assertThat(response.getName()).isEqualTo("Khoa Da liễu");
        }

        @Test
        @DisplayName("[Unhappy Path] Department not found — returns RESOURCE_NOT_FOUND")
        void getDepartment_missing_returnsNotFound() {
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.RESOURCE_NOT_FOUND, () -> service.getDepartment(DEPARTMENT_ID));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_UPDATE_DEPARTMENT")
    class UpdateDepartment {

        @Test
        @DisplayName("[Happy Path] Partial update — updates supplied fields only")
        void updateDepartment_partialRequest_updatesSuppliedFields() {
            Department existing = department(DEPARTMENT_ID);
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(existing));
            when(departmentRepository.saveAndFlush(any(Department.class))).thenAnswer(inv -> inv.getArgument(0));
            UpdateDepartmentRequest req = new UpdateDepartmentRequest();
            req.setName("  Khoa Dị ứng  ");
            req.setActive(false);

            DepartmentResponse result = service.updateDepartment(DEPARTMENT_ID, req);

            assertThat(result.getName()).isEqualTo("Khoa Dị ứng");
            assertThat(result.getDescription()).isEqualTo("Khám và điều trị da liễu");
            assertThat(result.getActive()).isFalse();
        }

        @Test
        @DisplayName("[Alternate Path] Explicit blank description — clears description to null")
        void updateDepartment_blankDescriptionProvided_clearsDescription() {
            Department existing = department(DEPARTMENT_ID);
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(existing));
            when(departmentRepository.saveAndFlush(any(Department.class))).thenAnswer(inv -> inv.getArgument(0));
            UpdateDepartmentRequest req = new UpdateDepartmentRequest();
            req.setDescription("   ");

            DepartmentResponse result = service.updateDepartment(DEPARTMENT_ID, req);

            assertThat(result.getDescription()).isNull();
        }

        @Test
        @DisplayName("[Unhappy Path] No fields supplied — returns MISSING_REQUIRED_PARAMETER")
        void updateDepartment_emptyRequest_returnsBadRequest() {
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(department(DEPARTMENT_ID)));

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.updateDepartment(DEPARTMENT_ID, new UpdateDepartmentRequest()));
        }

        @Test
        @DisplayName("[Unhappy Path] Blank name supplied — returns INVALID_PARAMETER_VALUE")
        void updateDepartment_blankName_returnsBadRequest() {
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(department(DEPARTMENT_ID)));
            UpdateDepartmentRequest req = new UpdateDepartmentRequest();
            req.setName("   ");

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.updateDepartment(DEPARTMENT_ID, req));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_DELETE_DEPARTMENT")
    class DeleteDepartment {

        @Test
        @DisplayName("[Happy Path] No attached clinics — deletes department")
        void deleteDepartment_unused_deletesDepartment() {
            Department existing = department(DEPARTMENT_ID);
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(existing));
            when(clinicRoomRepository.existsByDepartmentId(DEPARTMENT_ID)).thenReturn(false);

            service.deleteDepartment(DEPARTMENT_ID);

            verify(departmentRepository).delete(existing);
            verify(departmentRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Attached clinics exist — returns SLIDE_CONFLICT")
        void deleteDepartment_hasClinics_returnsConflict() {
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(department(DEPARTMENT_ID)));
            when(clinicRoomRepository.existsByDepartmentId(DEPARTMENT_ID)).thenReturn(true);

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.deleteDepartment(DEPARTMENT_ID));
            verify(departmentRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Exception Path] FK violation on flush — maps to SLIDE_CONFLICT")
        void deleteDepartment_fkViolation_mapsToConflict() {
            Department existing = department(DEPARTMENT_ID);
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(existing));
            when(clinicRoomRepository.existsByDepartmentId(DEPARTMENT_ID)).thenReturn(false);
            doThrow(new DataIntegrityViolationException("fk", new SQLException("fk", "23503")))
                    .when(departmentRepository).flush();

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.deleteDepartment(DEPARTMENT_ID));
        }

        @Test
        @DisplayName("[Exception Path] Optimistic lock failure — maps to RESOURCE_NOT_FOUND")
        void deleteDepartment_concurrentDelete_mapsToNotFound() {
            Department existing = department(DEPARTMENT_ID);
            when(departmentRepository.findById(DEPARTMENT_ID)).thenReturn(Optional.of(existing));
            when(clinicRoomRepository.existsByDepartmentId(DEPARTMENT_ID)).thenReturn(false);
            doThrow(new ObjectOptimisticLockingFailureException(Department.class, DEPARTMENT_ID))
                    .when(departmentRepository).flush();

            assertError(ErrorCode.RESOURCE_NOT_FOUND, () -> service.deleteDepartment(DEPARTMENT_ID));
        }
    }
}
