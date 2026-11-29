package com.example.drmayday.features.admin.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Employee;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.admin.dto.UpdateAdminPatientRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminStaffRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminUserRequest;
import com.example.drmayday.features.profile.dto.UpdatePersonProfileRequest;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.EmployeeRepository;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.PersonRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserManagementServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private PersonRepository personRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AdminUserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminUserServiceImpl(userAccountRepository, personRepository, patientRepository,
                employeeRepository, roleRepository, branchRepository, passwordEncoder);
    }

    @Test
    void updatePerson_updatesOnlyProvidedFields() {
        Person person = person();
        when(personRepository.findById(11L)).thenReturn(Optional.of(person));
        when(personRepository.saveAndFlush(person)).thenReturn(person);
        UpdatePersonProfileRequest request = new UpdatePersonProfileRequest();
        request.setFullName("  Updated Name  ");

        var response = service.updatePerson(11L, request);

        assertThat(response.fullName()).isEqualTo("Updated Name");
        assertThat(person.getPhoneNumber()).isEqualTo("0912345678");
        verify(personRepository).saveAndFlush(person);
    }

    @Test
    void updateUser_setsUsernameAndActiveFlag() {
        UserAccount account = account();
        when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
        when(userAccountRepository.existsByUsernameIgnoreCaseAndAccountIdNot("new.user", 21L)).thenReturn(false);
        when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

        var response = service.updateUser(21L, new UpdateAdminUserRequest("new.user", false));

        assertThat(response.username()).isEqualTo("new.user");
        assertThat(response.isActive()).isFalse();
    }

    @Test
    void deactivateUserPreservesAccountAndMarksItInactive() {
        UserAccount account = account();
        when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
        when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

        service.deactivateUser(21L);

        assertThat(account.getActive()).isFalse();
        verify(userAccountRepository).saveAndFlush(account);
    }

    @Test
    void assignUserRoleUpdatesOnlyTheRole() {
        UserAccount account = account();
        Role role = Role.builder().roleId(3L).name("bac_si").displayName("Bác sĩ").build();
        when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
        when(roleRepository.findById(3L)).thenReturn(Optional.of(role));
        when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

        var response = service.assignUserRole(21L, 3L);

        assertThat(response.roleId()).isEqualTo(3L);
        assertThat(account.getPerson().getPersonId()).isEqualTo(11L);
    }

    @Test
    void updatePatientRejectsHisCodeUsedByAnotherPatient() {
        Patient patient = Patient.builder().patientId(11L).person(person()).hisCode("HIS-1").build();
        when(patientRepository.findById(11L)).thenReturn(Optional.of(patient));
        when(patientRepository.existsByHisCodeAndPatientIdNot("HIS-2", 11L)).thenReturn(true);

        assertThatThrownBy(() -> service.updatePatient(11L,
                new UpdateAdminPatientRequest("HIS-2", null, null, null, null, null, null)))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS));
    }

    @Test
    void updateStaffReturnsBranchNotFoundWhenTargetDoesNotExist() {
        Employee employee = Employee.builder().employeeId(11L).person(person()).branchId(5L).build();
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));
        when(branchRepository.existsById(9L)).thenReturn(false);

        assertThatThrownBy(() -> service.updateStaff(11L, new UpdateAdminStaffRequest(9L)))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(ErrorCode.EMPLOYEE_BRANCH_NOT_FOUND));
    }

    private static Person person() {
        return Person.builder().personId(11L).fullName("Existing Name").phoneNumber("0912345678").build();
    }

    private static UserAccount account() {
        return UserAccount.builder().accountId(21L).person(person())
                .role(Role.builder().roleId(2L).name("benh_nhan").displayName("Bệnh nhân").build())
                .username("old.user").passwordHash("hash").active(true).build();
    }
}
