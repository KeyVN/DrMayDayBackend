package com.example.drmayday.features.admin.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Branch;
import com.example.drmayday.entity.Employee;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.admin.dto.CreatePatientRequest;
import com.example.drmayday.features.admin.dto.CreatePersonRequest;
import com.example.drmayday.features.admin.dto.CreateStaffRequest;
import com.example.drmayday.features.admin.dto.CreateUserRequest;
import com.example.drmayday.features.admin.dto.CreatedUserResponse;
import com.example.drmayday.features.admin.dto.UpdateAdminPatientRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminStaffRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminUserRequest;
import com.example.drmayday.features.profile.dto.EmployeeProfileResponse;
import com.example.drmayday.features.profile.dto.PatientProfileResponse;
import com.example.drmayday.features.profile.dto.PersonProfileResponse;
import com.example.drmayday.features.profile.dto.UpdatePersonProfileRequest;
import com.example.drmayday.features.security.JwtTokenProvider;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.EmployeeRepository;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.PersonRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    private static final long PERSON_ID = 101L;
    private static final long ROLE_ID = 2L;
    private static final long BRANCH_ID = 7L;
    private static final String HASHED_PASSWORD = "$2a$test-hash";

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private PersonRepository personRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    private AdminServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminServiceImpl(
                userAccountRepository,
                personRepository,
                patientRepository,
                employeeRepository,
                roleRepository,
                branchRepository,
                passwordEncoder,
                jwtTokenProvider);
    }

    private static Person person() {
        return Person.builder()
                .personId(PERSON_ID)
                .fullName("Existing Person")
                .phoneNumber("0912345678")
                .createdAt(OffsetDateTime.now().minusDays(1))
                .updatedAt(OffsetDateTime.now().minusDays(1))
                .build();
    }

    private static Role role() {
        return Role.builder().roleId(ROLE_ID).name("bac_si").displayName("Bác sĩ").build();
    }

    private static void assertError(ErrorCode expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("ADMIN_CREATE_PERSON")
    class CreatePersonTests {

        @Test
        @DisplayName("[Happy Path] Valid profile data — creates only a person record")
        void createPerson_validRequest_createsPersonOnly() {
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(invocation -> {
                Person saved = invocation.getArgument(0);
                saved.setPersonId(PERSON_ID);
                return saved;
            });
            CreatePersonRequest request = new CreatePersonRequest(
                    " New Person ",
                    "0999999999",
                    LocalDate.of(1990, 1, 2),
                    "Nu",
                    " Hà Nội ",
                    " Phường A ",
                    " Số 1 ");

            PersonProfileResponse response = service.createPerson(request);

            assertThat(response.personId()).isEqualTo(PERSON_ID);
            assertThat(response.fullName()).isEqualTo("New Person");
            assertThat(response.phoneNumber()).isEqualTo("0999999999");
            assertThat(response.dateOfBirth()).isEqualTo(LocalDate.of(1990, 1, 2));
            assertThat(response.createdAt()).isNotNull();
            assertThat(response.updatedAt()).isNotNull();
            verify(patientRepository, never()).save(any(Patient.class));
            verify(employeeRepository, never()).save(any(Employee.class));
            verify(userAccountRepository, never()).save(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Required fields missing — rejects request")
        void createPerson_missingRequiredFields_throwsBadRequest() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.createPerson(null));
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createPerson(new CreatePersonRequest(" ", "0999999999", null, null, null, null, null)));

            verify(personRepository, never()).saveAndFlush(any(Person.class));
        }
    }

    @Nested
    @DisplayName("ADMIN_CREATE_USER")
    class CreateUserTests {

        @Test
        @DisplayName("[Happy Path] Existing person and role — creates account without creating profiles")
        void createUser_validRequest_createsOnlyAccount() {
            Person person = person();
            Role role = role();
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person));
            when(userAccountRepository.existsByPerson_PersonId(PERSON_ID)).thenReturn(false);
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role));
            when(userAccountRepository.existsByUsernameIgnoreCase("doctor.101")).thenReturn(false);
            when(passwordEncoder.encode("Secret123!")).thenReturn(HASHED_PASSWORD);
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
                UserAccount saved = invocation.getArgument(0);
                saved.setAccountId(303L);
                return saved;
            });

            CreatedUserResponse response = service.createUser(
                    new CreateUserRequest(PERSON_ID, ROLE_ID, " doctor.101 ", "Secret123!", null));

            assertThat(response.userId()).isEqualTo(303L);
            assertThat(response.personId()).isEqualTo(PERSON_ID);
            assertThat(response.roleId()).isEqualTo(ROLE_ID);
            assertThat(response.username()).isEqualTo("doctor.101");
            assertThat(response.isActive()).isTrue();
            assertThat(response.createdAt()).isNotNull();
            verify(passwordEncoder).encode("Secret123!");
            verify(userAccountRepository).saveAndFlush(any(UserAccount.class));
            verify(patientRepository, never()).save(any(Patient.class));
            verify(employeeRepository, never()).save(any(Employee.class));
            verify(personRepository, never()).save(any(Person.class));
        }

        @Test
        @DisplayName("[Alternate Path] is_active false — creates an inactive account")
        void createUser_inactiveRequest_preservesInactiveStatus() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(userAccountRepository.existsByPerson_PersonId(PERSON_ID)).thenReturn(false);
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(userAccountRepository.existsByUsernameIgnoreCase("user.101")).thenReturn(false);
            when(passwordEncoder.encode("Secret123!")).thenReturn(HASHED_PASSWORD);
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
                UserAccount saved = invocation.getArgument(0);
                saved.setAccountId(303L);
                return saved;
            });

            CreatedUserResponse response = service.createUser(
                    new CreateUserRequest(PERSON_ID, ROLE_ID, "user.101", "Secret123!", false));

            assertThat(response.isActive()).isFalse();
        }

        @Test
        @DisplayName("[Unhappy Path] Person does not exist — returns person not found")
        void createUser_missingPerson_returnsNotFound() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.PERSON_NOT_FOUND,
                    () -> service.createUser(new CreateUserRequest(PERSON_ID, ROLE_ID, "user", "password", null)));
        }

        @Test
        @DisplayName("[Unhappy Path] Person already has an account — returns conflict")
        void createUser_accountAlreadyExists_returnsConflict() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(userAccountRepository.existsByPerson_PersonId(PERSON_ID)).thenReturn(true);

            assertError(ErrorCode.PERSON_ALREADY_HAS_USER_ACCOUNT,
                    () -> service.createUser(new CreateUserRequest(PERSON_ID, ROLE_ID, "user", "password", null)));

            verify(userAccountRepository, never()).saveAndFlush(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Role does not exist — returns invalid parameter")
        void createUser_invalidRole_returnsBadRequest() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(userAccountRepository.existsByPerson_PersonId(PERSON_ID)).thenReturn(false);
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.ROLE_NOT_FOUND,
                    () -> service.createUser(new CreateUserRequest(PERSON_ID, ROLE_ID, "user", "password", null)));
        }

        @Test
        @DisplayName("[Unhappy Path] Username already exists — returns invalid parameter")
        void createUser_duplicateUsername_returnsBadRequest() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(userAccountRepository.existsByPerson_PersonId(PERSON_ID)).thenReturn(false);
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(userAccountRepository.existsByUsernameIgnoreCase("user.101")).thenReturn(true);

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createUser(new CreateUserRequest(PERSON_ID, ROLE_ID, "user.101", "password", null)));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent account creation — maps unique person constraint to conflict")
        void createUser_uniquePersonConstraint_mapsToConflict() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(userAccountRepository.existsByPerson_PersonId(PERSON_ID)).thenReturn(false);
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            when(userAccountRepository.existsByUsernameIgnoreCase("user.101")).thenReturn(false);
            when(passwordEncoder.encode("password")).thenReturn(HASHED_PASSWORD);
            when(userAccountRepository.saveAndFlush(any(UserAccount.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate uq_tai_khoan_nguoi"));

            assertError(ErrorCode.PERSON_ALREADY_HAS_USER_ACCOUNT,
                    () -> service.createUser(new CreateUserRequest(PERSON_ID, ROLE_ID, "user.101", "password", null)));
        }
    }

    @Nested
    @DisplayName("ADMIN_CREATE_PATIENT")
    class CreatePatientTests {

        @Test
        @DisplayName("[Happy Path] Existing person — creates a patient profile only")
        void createPatient_validRequest_createsPatient() {
            Person person = person();
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person));
            when(patientRepository.existsById(PERSON_ID)).thenReturn(false);
            when(patientRepository.existsByHisCode("HIS-101")).thenReturn(false);
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(invocation -> {
                Patient saved = invocation.getArgument(0);
                saved.setPatientId(PERSON_ID);
                return saved;
            });

            PatientProfileResponse response = service.createPatient(new CreatePatientRequest(
                    PERSON_ID, " HIS-101 ", "Nong dan", "Kinh", "BHYT-1",
                    LocalDate.of(2030, 1, 1), "Contact, Address", "0987654321"));

            assertThat(response.personId()).isEqualTo(PERSON_ID);
            assertThat(response.hisCode()).isEqualTo("HIS-101");
            assertThat(response.occupation()).isEqualTo("Nong dan");
            assertThat(response.healthInsuranceNumber()).isEqualTo("BHYT-1");
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(employeeRepository, never()).save(any(Employee.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Person does not exist — returns person not found")
        void createPatient_missingPerson_returnsNotFound() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.PERSON_NOT_FOUND,
                    () -> service.createPatient(new CreatePatientRequest(PERSON_ID, null, null, null, null,
                            null, null, null)));
        }

        @Test
        @DisplayName("[Unhappy Path] Patient profile already exists — returns conflict")
        void createPatient_duplicatePerson_returnsConflict() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(patientRepository.existsById(PERSON_ID)).thenReturn(true);

            assertError(ErrorCode.PERSON_ALREADY_REGISTERED_AS_PATIENT,
                    () -> service.createPatient(new CreatePatientRequest(PERSON_ID, null, null, null, null,
                            null, null, null)));
        }

        @Test
        @DisplayName("[Unhappy Path] HIS code already exists — returns conflict")
        void createPatient_duplicateHisCode_returnsConflict() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(patientRepository.existsById(PERSON_ID)).thenReturn(false);
            when(patientRepository.existsByHisCode("HIS-101")).thenReturn(true);

            assertError(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS,
                    () -> service.createPatient(new CreatePatientRequest(PERSON_ID, "HIS-101", null, null, null,
                            null, null, null)));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent patient creation — maps primary key violation to conflict")
        void createPatient_primaryKeyConstraint_mapsToConflict() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(patientRepository.existsById(PERSON_ID)).thenReturn(false);
            when(patientRepository.saveAndFlush(any(Patient.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate pk_benh_nhan"));

            assertError(ErrorCode.PERSON_ALREADY_REGISTERED_AS_PATIENT,
                    () -> service.createPatient(new CreatePatientRequest(PERSON_ID, null, null, null, null,
                            null, null, null)));
        }
    }

    @Nested
    @DisplayName("ADMIN_CREATE_STAFF")
    class CreateStaffTests {

        @Test
        @DisplayName("[Happy Path] Existing person and branch — creates a staff profile only")
        void createStaff_validRequest_createsStaff() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(employeeRepository.existsById(PERSON_ID)).thenReturn(false);
            when(employeeRepository.saveAndFlush(any(Employee.class))).thenAnswer(invocation -> {
                Employee saved = invocation.getArgument(0);
                saved.setEmployeeId(PERSON_ID);
                return saved;
            });

            EmployeeProfileResponse response = service.createStaff(new CreateStaffRequest(PERSON_ID, BRANCH_ID));

            assertThat(response.personId()).isEqualTo(PERSON_ID);
            assertThat(response.branchId()).isEqualTo(BRANCH_ID);
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(patientRepository, never()).save(any(Patient.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Person does not exist — returns person not found")
        void createStaff_missingPerson_returnsNotFound() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.PERSON_NOT_FOUND,
                    () -> service.createStaff(new CreateStaffRequest(PERSON_ID, BRANCH_ID)));
        }

        @Test
        @DisplayName("[Unhappy Path] Branch does not exist — returns invalid parameter")
        void createStaff_missingBranch_returnsBadRequest() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(false);

            assertError(ErrorCode.BRANCH_NOT_FOUND,
                    () -> service.createStaff(new CreateStaffRequest(PERSON_ID, BRANCH_ID)));
        }

        @Test
        @DisplayName("[Unhappy Path] Employee profile already exists — returns conflict")
        void createStaff_duplicatePerson_returnsConflict() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(employeeRepository.existsById(PERSON_ID)).thenReturn(true);

            assertError(ErrorCode.PERSON_ALREADY_REGISTERED_AS_EMPLOYEE,
                    () -> service.createStaff(new CreateStaffRequest(PERSON_ID, BRANCH_ID)));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent staff creation — maps primary key violation to conflict")
        void createStaff_primaryKeyConstraint_mapsToConflict() {
            when(personRepository.findById(PERSON_ID)).thenReturn(Optional.of(person()));
            when(branchRepository.existsById(BRANCH_ID)).thenReturn(true);
            when(employeeRepository.existsById(PERSON_ID)).thenReturn(false);
            when(employeeRepository.saveAndFlush(any(Employee.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate pk_nhan_vien"));

            assertError(ErrorCode.PERSON_ALREADY_REGISTERED_AS_EMPLOYEE,
                    () -> service.createStaff(new CreateStaffRequest(PERSON_ID, BRANCH_ID)));
        }
    }

    @Nested
    @DisplayName("ADMIN_LIST_PERSONS")
    class ListPersonsTests {
        @Test
        @DisplayName("[Happy Path] Keyword and page supplied — returns matching people")
        void listPersons_keywordAndPage_returnsPage() {
            when(personRepository.searchAdminPersons(eq("Existing"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(java.util.List.of(managementPerson()), PageRequest.of(0, 20), 1));

            var response = service.listPersons("Existing", 1, 20);

            assertThat(response.items()).hasSize(1);
            assertThat(response.items().get(0).personId()).isEqualTo(11L);
            assertThat(response.items().get(0).fullName()).isEqualTo("Existing Name");
        }
    }

    @Nested
    @DisplayName("ADMIN_GET_PERSON")
    class GetPersonTests {
        @Test
        @DisplayName("[Happy Path] Person exists — returns person details")
        void getPerson_existingPerson_returnsDetails() {
            when(personRepository.findById(11L)).thenReturn(Optional.of(managementPerson()));

            var response = service.getPerson(11L);

            assertThat(response.personId()).isEqualTo(11L);
            assertThat(response.fullName()).isEqualTo("Existing Name");
        }
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_PERSON")
    class UpdatePersonTests {
        @Test
        @DisplayName("[Happy Path] Person fields supplied — updates only the requested fields")
        void updatePerson_providedFields_updatesPerson() {
            Person person = managementPerson();
            when(personRepository.findById(11L)).thenReturn(Optional.of(person));
            when(personRepository.saveAndFlush(person)).thenReturn(person);
            UpdatePersonProfileRequest request = new UpdatePersonProfileRequest();
            request.setFullName("  Updated Name  ");

            var response = service.updatePerson(11L, request);

            assertThat(response.fullName()).isEqualTo("Updated Name");
            assertThat(person.getPhoneNumber()).isEqualTo("0912345678");
            verify(personRepository).saveAndFlush(person);
        }
    }

    @Nested
    @DisplayName("ADMIN_LIST_USERS")
    class ListUsersTests {
        @Test
        @DisplayName("[Alternate Path] Role and active filters supplied — returns filtered users")
        void listUsers_roleAndStatusFilters_returnsPage() {
            when(userAccountRepository.searchAdminUsers(eq("doctor"), eq(2L), eq(true), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(java.util.List.of(managementAccount()), PageRequest.of(0, 20), 1));

            var response = service.listUsers("doctor", 2L, true, 1, 20);

            assertThat(response.items()).hasSize(1);
            assertThat(response.items().get(0).userId()).isEqualTo(21L);
            assertThat(response.items().get(0).username()).isEqualTo("old.user");
        }
    }

    @Nested
    @DisplayName("ADMIN_GET_USER")
    class GetUserTests {
        @Test
        @DisplayName("[Happy Path] Account exists — returns account, person, and role details")
        void getUser_existingUser_returnsDetails() {
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(managementAccount()));

            var response = service.getUser(21L);

            assertThat(response.userId()).isEqualTo(21L);
            assertThat(response.username()).isEqualTo("old.user");
            assertThat(response.roleName()).isEqualTo("benh_nhan");
        }
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_USER")
    class UpdateUserTests {
        @Test
        @DisplayName("[Happy Path] Valid username and active status supplied — updates account")
        void updateUser_validUpdate_updatesAccount() {
            UserAccount account = managementAccount();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
            when(userAccountRepository.existsByUsernameIgnoreCaseAndAccountIdNot("new.user", 21L)).thenReturn(false);
            when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

            var response = service.updateUser(21L, new UpdateAdminUserRequest("new.user", false));

            assertThat(response.username()).isEqualTo("new.user");
            assertThat(response.isActive()).isFalse();
            verify(jwtTokenProvider).invalidateUserTokens(21L);
        }

        @Test
        @DisplayName("[Alternate Path] Kích hoạt lại hoặc giữ nguyên trạng thái thì không thu hồi token")
        void updateUser_activeTrueOrNull_doesNotInvalidateTokens() {
            UserAccount account = managementAccount();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
            when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

            service.updateUser(21L, new UpdateAdminUserRequest(null, true));

            verify(jwtTokenProvider, never()).invalidateUserTokens(21L);
        }
    }

    @Nested
    @DisplayName("ADMIN_DELETE_USER")
    class DeactivateUserTests {
        @Test
        @DisplayName("[Happy Path] Existing account — deactivates without deleting it")
        void deactivateUser_existingAccount_marksInactive() {
            UserAccount account = managementAccount();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
            when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

            service.deactivateUser(21L);

            assertThat(account.getActive()).isFalse();
            verify(userAccountRepository).saveAndFlush(account);
            verify(jwtTokenProvider).invalidateUserTokens(21L);
        }
    }

    @Nested
    @DisplayName("ADMIN_ASSIGN_USER_ROLE")
    class AssignUserRoleTests {
        @Test
        @DisplayName("[Happy Path] Existing account and role — updates the assigned role")
        void assignUserRole_validRole_updatesRole() {
            UserAccount account = managementAccount();
            Role role = Role.builder().roleId(3L).name("bac_si").displayName("Bác sĩ").build();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
            when(roleRepository.findById(3L)).thenReturn(Optional.of(role));
            when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

            var response = service.assignUserRole(21L, 3L);

            assertThat(response.roleId()).isEqualTo(3L);
            assertThat(account.getPerson().getPersonId()).isEqualTo(11L);
            verify(jwtTokenProvider).invalidateUserTokens(21L);
        }

        @Test
        @DisplayName("[Alternate Path] Gán lại đúng vai trò hiện tại thì không thu hồi token")
        void assignUserRole_sameRole_doesNotInvalidateTokens() {
            UserAccount account = managementAccount();
            Role sameRole = Role.builder().roleId(2L).name("benh_nhan").displayName("Bệnh nhân").build();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(account));
            when(roleRepository.findById(2L)).thenReturn(Optional.of(sameRole));
            when(userAccountRepository.saveAndFlush(account)).thenReturn(account);

            service.assignUserRole(21L, 2L);

            verify(jwtTokenProvider, never()).invalidateUserTokens(21L);
        }
    }

    @Nested
    @DisplayName("ADMIN_LIST_PATIENTS")
    class ListPatientsTests {
        @Test
        @DisplayName("[Alternate Path] Keyword and occupation supplied — returns matching patients")
        void listPatients_keywordAndOccupation_returnsPage() {
            Patient patient = Patient.builder().patientId(11L).person(managementPerson())
                    .hisCode("HIS-1").occupation("Nong dan").build();
            when(patientRepository.searchAdminPatients(eq("HIS"), eq("Nong dan"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(java.util.List.of(patient), PageRequest.of(0, 20), 1));

            var response = service.listPatients("HIS", "Nong dan", 1, 20);

            assertThat(response.items()).hasSize(1);
            assertThat(response.items().get(0).personId()).isEqualTo(11L);
            assertThat(response.items().get(0).hisCode()).isEqualTo("HIS-1");
        }
    }

    @Nested
    @DisplayName("ADMIN_GET_PATIENT")
    class GetPatientTests {
        @Test
        @DisplayName("[Happy Path] Patient profile exists — returns patient details")
        void getPatient_existingPatient_returnsDetails() {
            Patient patient = Patient.builder().patientId(11L).person(managementPerson())
                    .hisCode("HIS-1").occupation("Nong dan").build();
            when(patientRepository.findById(11L)).thenReturn(Optional.of(patient));

            var response = service.getPatient(11L);

            assertThat(response.personId()).isEqualTo(11L);
            assertThat(response.fullName()).isEqualTo("Existing Name");
            assertThat(response.hisCode()).isEqualTo("HIS-1");
        }
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_PATIENT")
    class UpdatePatientTests {
        @Test
        @DisplayName("[Unhappy Path] HIS code already exists — rejects the update")
        void updatePatient_duplicateHisCode_throwsConflict() {
            Patient patient = Patient.builder().patientId(11L).person(managementPerson()).hisCode("HIS-1").build();
            when(patientRepository.findById(11L)).thenReturn(Optional.of(patient));
            when(patientRepository.existsByHisCodeAndPatientIdNot("HIS-2", 11L)).thenReturn(true);

            assertThatThrownBy(() -> service.updatePatient(11L,
                    new UpdateAdminPatientRequest("HIS-2", null, null, null, null, null, null)))
                    .isInstanceOfSatisfying(AppException.class,
                            exception -> assertThat(exception.getErrorCode())
                                    .isEqualTo(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS));
        }
    }

    @Nested
    @DisplayName("ADMIN_LIST_STAFF")
    class ListStaffTests {
        @Test
        @DisplayName("[Alternate Path] Branch and keyword supplied — returns matching staff")
        void listStaff_branchAndKeyword_returnsPage() {
            Employee employee = Employee.builder().employeeId(11L).person(managementPerson()).branchId(5L).build();
            when(branchRepository.existsById(5L)).thenReturn(true);
            when(employeeRepository.searchAdminEmployees(eq(5L), eq("Existing"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(java.util.List.of(employee), PageRequest.of(0, 20), 1));

            var response = service.listStaff(5L, "Existing", 1, 20);

            assertThat(response.items()).hasSize(1);
            assertThat(response.items().get(0).personId()).isEqualTo(11L);
            assertThat(response.items().get(0).branchId()).isEqualTo(5L);
        }
    }

    @Nested
    @DisplayName("ADMIN_GET_STAFF")
    class GetStaffTests {
        @Test
        @DisplayName("[Happy Path] Staff profile exists — returns staff and branch details")
        void getStaff_existingStaff_returnsDetails() {
            Employee employee = Employee.builder().employeeId(11L).person(managementPerson()).branchId(5L).build();
            when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));

            var response = service.getStaff(11L);

            assertThat(response.personId()).isEqualTo(11L);
            assertThat(response.fullName()).isEqualTo("Existing Name");
            assertThat(response.branchId()).isEqualTo(5L);
        }
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_STAFF")
    class UpdateStaffTests {
        @Test
        @DisplayName("[Happy Path] Valid target branch — updates branch and returns refreshed branch name")
        void updateStaff_validBranch_updatesBranchAndReturnsBranchName() {
            Employee employee = Employee.builder().employeeId(11L).person(managementPerson()).branchId(5L).build();
            Branch branch = Branch.builder().branchId(9L).name("Chi nhánh Cầu Giấy").address("HN").active(true).build();
            when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));
            when(branchRepository.findById(9L)).thenReturn(Optional.of(branch));
            when(employeeRepository.saveAndFlush(employee)).thenReturn(employee);

            var response = service.updateStaff(11L, new UpdateAdminStaffRequest(9L));

            assertThat(response.branchId()).isEqualTo(9L);
            assertThat(response.branchName()).isEqualTo("Chi nhánh Cầu Giấy");
        }

        @Test
        @DisplayName("[Unhappy Path] Target branch does not exist — rejects the update")
        void updateStaff_missingBranch_throwsNotFound() {
            Employee employee = Employee.builder().employeeId(11L).person(managementPerson()).branchId(5L).build();
            when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee));
            when(branchRepository.findById(9L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.updateStaff(11L, new UpdateAdminStaffRequest(9L)))
                    .isInstanceOfSatisfying(AppException.class,
                            exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BRANCH_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("ADMIN_PROTECTION_GUARDS")
    class AdminProtectionTests {
        @Test
        @DisplayName("[Unhappy Path] Admin cannot deactivate own logged-in account")
        void deactivateUser_selfAccount_throwsConflict() {
            UserAccount adminAccount = UserAccount.builder()
                    .accountId(21L)
                    .person(managementPerson())
                    .username("admin.self")
                    .role(Role.builder().roleId(1L).name("admin").displayName("Quản trị viên").build())
                    .active(true)
                    .build();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(adminAccount));
            UserPrincipal principal = UserPrincipal.create(21L, 11L, "0912345678", "admin");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            try {
                assertError(ErrorCode.SLIDE_CONFLICT, () -> service.deactivateUser(21L));
                verify(userAccountRepository, never()).saveAndFlush(any());
                verify(jwtTokenProvider, never()).invalidateUserTokens(21L);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }

        @Test
        @DisplayName("[Unhappy Path] Cannot deactivate last active admin account")
        void deactivateUser_lastActiveAdmin_throwsConflict() {
            SecurityContextHolder.clearContext();
            UserAccount adminAccount = UserAccount.builder()
                    .accountId(21L)
                    .person(managementPerson())
                    .username("admin.last")
                    .role(Role.builder().roleId(1L).name("admin").displayName("Quản trị viên").build())
                    .active(true)
                    .build();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(adminAccount));
            when(userAccountRepository.countByRole_NameIgnoreCaseAndActiveTrueAndAccountIdNot("admin", 21L))
                    .thenReturn(0L);

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.deactivateUser(21L));
            verify(userAccountRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Cannot demote last active admin account")
        void assignUserRole_lastActiveAdminDemotion_throwsConflict() {
            SecurityContextHolder.clearContext();
            UserAccount adminAccount = UserAccount.builder()
                    .accountId(21L)
                    .person(managementPerson())
                    .username("admin.last")
                    .role(Role.builder().roleId(1L).name("admin").displayName("Quản trị viên").build())
                    .active(true)
                    .build();
            Role doctorRole = Role.builder().roleId(3L).name("bac_si").displayName("Bác sĩ").build();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(adminAccount));
            when(roleRepository.findById(3L)).thenReturn(Optional.of(doctorRole));
            when(userAccountRepository.countByRole_NameIgnoreCaseAndActiveTrueAndAccountIdNot("admin", 21L))
                    .thenReturn(0L);

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.assignUserRole(21L, 3L));
            verify(userAccountRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Happy Path] Deactivating a non-last admin by another admin succeeds and invalidates tokens")
        void updateUser_deactivateNonLastAdminByOtherCaller_succeeds() {
            UserAccount adminAccount = UserAccount.builder()
                    .accountId(21L)
                    .person(managementPerson())
                    .username("admin.other")
                    .role(Role.builder().roleId(1L).name("admin").displayName("Quản trị viên").build())
                    .active(true)
                    .build();
            when(userAccountRepository.findById(21L)).thenReturn(Optional.of(adminAccount));
            when(userAccountRepository.countByRole_NameIgnoreCaseAndActiveTrueAndAccountIdNot("admin", 21L))
                    .thenReturn(1L);
            when(userAccountRepository.saveAndFlush(adminAccount)).thenReturn(adminAccount);

            UserPrincipal caller = UserPrincipal.create(99L, 99L, "0988888888", "admin");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(caller, null, caller.getAuthorities()));
            try {
                var response = service.updateUser(21L, new UpdateAdminUserRequest(null, false));
                assertThat(response.isActive()).isFalse();
                verify(jwtTokenProvider).invalidateUserTokens(21L);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
    }

    private static Person managementPerson() {
        return Person.builder().personId(11L).fullName("Existing Name").phoneNumber("0912345678").build();
    }

    private static UserAccount managementAccount() {
        return UserAccount.builder().accountId(21L).person(managementPerson())
                .role(Role.builder().roleId(2L).name("benh_nhan").displayName("Bệnh nhân").build())
                .username("old.user").passwordHash("hash").active(true).build();
    }

}
