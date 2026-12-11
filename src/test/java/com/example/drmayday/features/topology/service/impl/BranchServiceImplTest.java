package com.example.drmayday.features.topology.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Branch;
import com.example.drmayday.features.topology.dto.BranchResponse;
import com.example.drmayday.features.topology.dto.CreateBranchRequest;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateBranchRequest;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.ClinicRoomRepository;
import com.example.drmayday.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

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
class BranchServiceImplTest {

    @Mock
    private BranchRepository branchRepository;
    @Mock
    private com.example.drmayday.repository.DepartmentRepository departmentRepository;
    @Mock
    private ClinicRoomRepository clinicRoomRepository;
    @Mock
    private EmployeeRepository employeeRepository;

    private BranchServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BranchServiceImpl(
                branchRepository, clinicRoomRepository, employeeRepository, departmentRepository);
    }

    private Branch branch(long id) {
        return new Branch(id, "Central clinic", "1 Main Street", "0123456789", true);
    }

    private static CreateBranchRequest createRequest() {
        CreateBranchRequest request = new CreateBranchRequest();
        request.setBranchName("  North clinic ");
        request.setAddress(" Address ");
        request.setPhoneNumber(" 0123456789 ");
        return request;
    }

    private static void assertError(ErrorCode expected, Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("TOPOLOGY_CREATE_BRANCH")
    class CreateBranch {
        @Test
        @DisplayName("[Happy Path] Valid request — creates branch with normalized values")
        void createBranch_validRequest_persistsBranch() {
            when(branchRepository.saveAndFlush(any(Branch.class))).thenAnswer(invocation -> {
                Branch saved = invocation.getArgument(0);
                saved.setBranchId(1L);
                return saved;
            });

            BranchResponse response = service.createBranch(createRequest());

            ArgumentCaptor<Branch> captor = ArgumentCaptor.forClass(Branch.class);
            verify(branchRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getName()).isEqualTo("North clinic");
            assertThat(captor.getValue().getAddress()).isEqualTo("Address");
            assertThat(captor.getValue().getActive()).isTrue();
            assertThat(response.getBranchId()).isEqualTo(1L);
        }

        @Test
        @DisplayName("[Alternate Path] is_active false — persists inactive branch")
        void createBranch_inactiveRequest_persistsInactiveBranch() {
            CreateBranchRequest request = createRequest();
            request.setActive(false);
            when(branchRepository.saveAndFlush(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));

            service.createBranch(request);

            ArgumentCaptor<Branch> captor = ArgumentCaptor.forClass(Branch.class);
            verify(branchRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getActive()).isFalse();
        }

        @Test
        @DisplayName("[Exception Path] Repository fails — propagates the original exception")
        void createBranch_repositoryFailure_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(branchRepository.saveAndFlush(any(Branch.class))).thenThrow(failure);

            assertThatThrownBy(() -> service.createBranch(createRequest())).isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_LIST_BRANCHES")
    class ListBranches {
        @Test
        @DisplayName("[Happy Path] Filters and pagination supplied — returns page metadata and branches")
        void getListBranches_filtersAndPagination_returnsPage() {
            Branch branch = branch(2L);
            when(branchRepository.searchBranches(
                    false, "north", PageRequest.of(1, 5, Sort.by(Sort.Direction.ASC, "branchId"))))
                    .thenReturn(new PageImpl<>(List.of(branch), PageRequest.of(1, 5), 6));

            TopologyPageResponse<BranchResponse> result = service.getListBranches(false, " north ", 2, 5);

                assertThat(result.items()).extracting((BranchResponse response) -> response.getBranchId())
                    .containsExactly(2L);
            assertThat(result.page()).isEqualTo(2);
            assertThat(result.pageSize()).isEqualTo(5);
            assertThat(result.totalItems()).isEqualTo(6);
            assertThat(result.totalPages()).isEqualTo(2);
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid pagination — rejects invalid page size")
        void getListBranches_invalidPagination_returnsValidationError() {
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.getListBranches(null, null, 1, 101));
            verify(branchRepository, never()).searchBranches(any(), any(), any());
        }

        @Test
        @DisplayName("[Exception Path] Repository fails — propagates the original exception")
        void getListBranches_repositoryFailure_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(branchRepository.searchBranches(any(), any(), any())).thenThrow(failure);

            assertThatThrownBy(() -> service.getListBranches(null, null, 1, 20)).isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_GET_BRANCH")
    class GetBranch {
        @Test
        @DisplayName("[Happy Path] Existing branch — returns its details")
        void getBranch_existingBranch_returnsDetails() {
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch(7L)));

            assertThat(service.getBranch(7L).getBranchName()).isEqualTo("Central clinic");
        }

        @Test
        @DisplayName("[Unhappy Path] Branch does not exist — returns branch-not-found")
        void getBranch_missingBranch_returnsNotFound() {
            when(branchRepository.findById(404L)).thenReturn(Optional.empty());

            assertError(ErrorCode.BRANCH_NOT_FOUND, () -> service.getBranch(404L));
        }

        @Test
        @DisplayName("[Exception Path] Repository fails — propagates the original exception")
        void getBranch_repositoryFailure_propagatesException() {
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(branchRepository.findById(7L)).thenThrow(failure);

            assertThatThrownBy(() -> service.getBranch(7L)).isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_UPDATE_BRANCH")
    class UpdateBranch {
        @Test
        @DisplayName("[Happy Path] Partial update — changes supplied fields only")
        void updateBranch_partialRequest_updatesBranch() {
            Branch branch = branch(7L);
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch));
            when(branchRepository.saveAndFlush(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));
            UpdateBranchRequest request = new UpdateBranchRequest();
            request.setBranchName(" New name ");
            request.setActive(false);

            BranchResponse result = service.updateBranch(7L, request);

            assertThat(result.getBranchName()).isEqualTo("New name");
            assertThat(result.getAddress()).isEqualTo("1 Main Street");
            assertThat(result.getActive()).isFalse();
        }

        @Test
        @DisplayName("[Alternate Path] Explicit null phone_number — clears the stored number")
        void updateBranch_nullPhoneNumber_clearsPhone() {
            Branch branch = branch(7L);
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch));
            when(branchRepository.saveAndFlush(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));
            UpdateBranchRequest request = new UpdateBranchRequest();
            request.setPhoneNumber(null);

            assertThat(service.updateBranch(7L, request).getPhoneNumber()).isNull();
        }

        @Test
        @DisplayName("[Unhappy Path] No fields supplied — returns missing-parameter error")
        void updateBranch_emptyRequest_returnsMissingParameter() {
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch(7L)));

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.updateBranch(7L, new UpdateBranchRequest()));
            verify(branchRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Exception Path] Repository fails to save — propagates the original exception")
        void updateBranch_repositoryFailure_propagatesException() {
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch(7L)));
            IllegalStateException failure = new IllegalStateException("database unavailable");
            when(branchRepository.saveAndFlush(any(Branch.class))).thenThrow(failure);
            UpdateBranchRequest request = new UpdateBranchRequest();
            request.setActive(false);

            assertThatThrownBy(() -> service.updateBranch(7L, request)).isSameAs(failure);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_DELETE_BRANCH")
    class DeleteBranch {
        @Test
        @DisplayName("[Happy Path] No clinic or employee references — deletes branch")
        void deleteBranch_noDependencies_deletesBranch() {
            Branch branch = branch(7L);
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch));

            service.deleteBranch(7L);

            verify(branchRepository).delete(branch);
            verify(branchRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Dependent department exists — returns conflict")
        void deleteBranch_hasDepartment_returnsConflict() {
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch(7L)));
            when(departmentRepository.existsByBranchId(7L)).thenReturn(true);

            assertError(ErrorCode.BRANCH_HAS_DEPENDENCIES, () -> service.deleteBranch(7L));
            verify(branchRepository, never()).delete(any(Branch.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Dependent clinic exists — returns conflict")
        void deleteBranch_hasClinic_returnsConflict() {
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch(7L)));
            when(clinicRoomRepository.existsByBranchId(7L)).thenReturn(true);

            assertError(ErrorCode.BRANCH_HAS_DEPENDENCIES, () -> service.deleteBranch(7L));
            verify(branchRepository, never()).delete(any(Branch.class));
        }

        @Test
        @DisplayName("[Exception Path] Database fails during delete — propagates the original exception")
        void deleteBranch_repositoryFailure_propagatesException() {
            when(branchRepository.findById(7L)).thenReturn(Optional.of(branch(7L)));
            IllegalStateException failure = new IllegalStateException("database unavailable");
            doThrow(failure).when(branchRepository).flush();

            assertThatThrownBy(() -> service.deleteBranch(7L)).isSameAs(failure);
        }
    }
}
