package com.example.drmayday.features.admin.service.impl;

import com.example.drmayday.features.admin.dto.AdminPageResponse;
import com.example.drmayday.features.admin.dto.AdminPatientResponse;
import com.example.drmayday.features.admin.dto.AdminPatientSummaryResponse;
import com.example.drmayday.features.admin.dto.AdminPersonSummaryResponse;
import com.example.drmayday.features.admin.dto.AdminStaffResponse;
import com.example.drmayday.features.admin.dto.AdminUserDetailsResponse;
import com.example.drmayday.features.admin.dto.AdminUserResponse;
import com.example.drmayday.features.admin.dto.AdminUserUpdateResponse;
import com.example.drmayday.features.admin.dto.AssignedUserRoleResponse;
import com.example.drmayday.features.admin.dto.CreatePatientRequest;
import com.example.drmayday.features.admin.dto.CreatePersonRequest;
import com.example.drmayday.features.admin.dto.CreateStaffRequest;
import com.example.drmayday.features.admin.dto.CreateUserRequest;
import com.example.drmayday.features.admin.dto.CreatedUserResponse;
import com.example.drmayday.features.admin.dto.UpdateAdminPatientRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminStaffRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminUserRequest;
import com.example.drmayday.features.admin.dto.UpdatedAdminStaffResponse;
import com.example.drmayday.entity.Branch;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Employee;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.entity.Role;
import com.example.drmayday.features.admin.service.AdminService;
import com.example.drmayday.features.profile.dto.EmployeeProfileResponse;
import com.example.drmayday.features.profile.dto.PatientProfileResponse;
import com.example.drmayday.features.profile.dto.PersonProfileResponse;
import com.example.drmayday.features.profile.dto.UpdatePersonProfileRequest;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.PersonRepository;
import com.example.drmayday.repository.EmployeeRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.features.security.JwtTokenProvider;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

@Service
public class AdminServiceImpl implements AdminService {

    private static final String ADMIN_ROLE_NAME = "admin";

    private final UserAccountRepository userAccountRepository;
    private final PersonRepository personRepository;
    private final PatientRepository patientRepository;
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AdminServiceImpl(UserAccountRepository userAccountRepository,
                                PersonRepository personRepository,
                                PatientRepository patientRepository,
                                EmployeeRepository employeeRepository,
                                RoleRepository roleRepository,
                                BranchRepository branchRepository,
                                PasswordEncoder passwordEncoder,
                                JwtTokenProvider jwtTokenProvider) {
        this.userAccountRepository = userAccountRepository;
        this.personRepository = personRepository;
        this.patientRepository = patientRepository;
        this.employeeRepository = employeeRepository;
        this.roleRepository = roleRepository;
        this.branchRepository = branchRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /** ADMIN_LIST_PERSONS - Searches people by name or phone with one-based pagination. */
    @Override
    @Transactional(readOnly = true)
    public AdminPageResponse<AdminPersonSummaryResponse> listPersons(String keyword, int page, int pageSize) {
        var persons = personRepository.searchAdminPersons(normalize(keyword), pageable(page, pageSize, "personId"));
        return pageResponse(persons, page, pageSize, AdminPersonSummaryResponse::from);
    }

    /** ADMIN_GET_PERSON - Returns a person by ID. */
    @Override
    @Transactional(readOnly = true)
    public PersonProfileResponse getPerson(Long personId) {
        return PersonProfileResponse.from(personRepository.findById(personId)
                .orElseThrow(() -> new AppException(ErrorCode.PERSON_NOT_FOUND)));
    }

    /** ADMIN_UPDATE_PERSON - Updates supplied person fields without changing the person ID. */
    @Override
    @Transactional
    public PersonProfileResponse updatePerson(Long personId, UpdatePersonProfileRequest request) {
        if (request == null || !request.hasUpdates()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        Person person = personRepository.findById(personId)
                .orElseThrow(() -> new AppException(ErrorCode.PERSON_NOT_FOUND));
        if (request.getFullName() != null) {
            if (request.getFullName().isBlank()) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
            }
            person.setFullName(request.getFullName().trim());
        }
        if (request.getDateOfBirth() != null) person.setBirthDate(request.getDateOfBirth());
        if (request.getGender() != null) person.setGender(request.getGender());
        if (request.getPhoneNumber() != null) person.setPhoneNumber(request.getPhoneNumber());
        if (request.getProvinceCity() != null) person.setProvinceCity(request.getProvinceCity());
        if (request.getWardCommune() != null) person.setCommuneWard(request.getWardCommune());
        if (request.getStreetAddress() != null) person.setStreetAddress(request.getStreetAddress());
        return PersonProfileResponse.from(personRepository.saveAndFlush(person));
    }

    /** ADMIN_LIST_USERS - Lists accounts with linked person and role data; supports search, filtering, and pagination. */
    @Override
    @Transactional(readOnly = true)
    public AdminPageResponse<AdminUserResponse> listUsers(
            String keyword, Long roleId, Boolean active, int page, int pageSize) {
        var users = userAccountRepository.searchAdminUsers(normalize(keyword), roleId, active,
                pageable(page, pageSize, "accountId"));
        return pageResponse(users, page, pageSize, AdminUserResponse::from);
    }

    /** ADMIN_GET_USER - Returns account details and linked person and role information without password data. */
    @Override
    @Transactional(readOnly = true)
    public AdminUserDetailsResponse getUser(Long userId) {
        return AdminUserDetailsResponse.from(userAccountRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND)));
    }

    /** ADMIN_UPDATE_USER - Updates username and active status; role changes use ADMIN_ASSIGN_USER_ROLE. */
    @Override
    @Transactional
    public AdminUserUpdateResponse updateUser(Long userId, UpdateAdminUserRequest request) {
        if (request == null || !request.hasUpdates()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND));
        if (request.username() != null) {
            String username = request.username().trim();
            if (username.isBlank() || username.length() > 100
                    || userAccountRepository.existsByUsernameIgnoreCaseAndAccountIdNot(username, userId)) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
            }
            account.setUsername(username);
        }
        if (Boolean.FALSE.equals(request.isActive())) {
            assertNotSelfOrLastActiveAdmin(account, true, account.getRole());
        }
        if (request.isActive() != null) account.setActive(request.isActive());
        try {
            UserAccount saved = userAccountRepository.saveAndFlush(account);
            if (Boolean.FALSE.equals(request.isActive())) {
                jwtTokenProvider.invalidateUserTokens(userId);
            }
            return AdminUserUpdateResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "uq_tai_khoan_ten_dang_nhap")) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
            }
            throw exception;
        }
    }

    /** ADMIN_DELETE_USER - Deactivates an account while retaining person and medical records. */
    @Override
    @Transactional
    public void deactivateUser(Long userId) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND));
        assertNotSelfOrLastActiveAdmin(account, true, account.getRole());
        account.setActive(false);
        userAccountRepository.saveAndFlush(account);
        jwtTokenProvider.invalidateUserTokens(userId);
    }

    /** ADMIN_ASSIGN_USER_ROLE - Changes only the account's role without creating or changing patient/staff profiles. */
    @Override
    @Transactional
    public AssignedUserRoleResponse assignUserRole(Long userId, Long roleId) {
        if (roleId == null) throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND));
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_FOUND));
        assertNotSelfOrLastActiveAdmin(account, false, role);
        Long previousRoleId = account.getRole() != null ? account.getRole().getRoleId() : null;
        account.setRole(role);
        UserAccount saved = userAccountRepository.saveAndFlush(account);
        if (!Objects.equals(previousRoleId, role.getRoleId())) {
            jwtTokenProvider.invalidateUserTokens(userId);
        }
        return AssignedUserRoleResponse.from(saved);
    }

    /** ADMIN_LIST_PATIENTS - Lists patient profiles joined with person data. */
    @Override
    @Transactional(readOnly = true)
    public AdminPageResponse<AdminPatientSummaryResponse> listPatients(
            String keyword, String occupation, int page, int pageSize) {
        if (occupation != null && !occupation.matches("^(Cong nhan|Nong dan|Hoc sinh - Sinh vien|Can bo cong chuc|Khac)$")) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        var patients = patientRepository.searchAdminPatients(normalize(keyword), normalize(occupation),
                pageable(page, pageSize, "patientId"));
        return pageResponse(patients, page, pageSize, AdminPatientSummaryResponse::from);
    }

    /** ADMIN_GET_PATIENT - Returns person and patient details. */
    @Override
    @Transactional(readOnly = true)
    public AdminPatientResponse getPatient(Long personId) {
        return AdminPatientResponse.from(patientRepository.findById(personId)
                .orElseThrow(() -> new AppException(ErrorCode.PATIENT_PROFILE_NOT_FOUND)));
    }

    /** ADMIN_UPDATE_PATIENT - Updates patient-specific administrative fields only. */
    @Override
    @Transactional
    public PatientProfileResponse updatePatient(Long personId, UpdateAdminPatientRequest request) {
        if (request == null || !request.hasUpdates()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        Patient patient = patientRepository.findById(personId)
                .orElseThrow(() -> new AppException(ErrorCode.PATIENT_PROFILE_NOT_FOUND));
        if (request.hisCode() != null) {
            String hisCode = trimToNull(request.hisCode());
            if (hisCode != null && patientRepository.existsByHisCodeAndPatientIdNot(hisCode, personId)) {
                throw new AppException(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS);
            }
            patient.setHisCode(hisCode);
        }
        if (request.occupation() != null) patient.setOccupation(request.occupation());
        if (request.ethnicity() != null) patient.setEthnicity(trimToNull(request.ethnicity()));
        if (request.healthInsuranceNumber() != null) {
            patient.setHealthInsuranceNumber(trimToNull(request.healthInsuranceNumber()));
        }
        if (request.healthInsuranceValidUntil() != null) {
            patient.setHealthInsuranceValidUntil(request.healthInsuranceValidUntil());
        }
        if (request.emergencyContactNameAndAddress() != null) {
            patient.setEmergencyContactNameAndAddress(trimToNull(request.emergencyContactNameAndAddress()));
        }
        if (request.emergencyContactPhoneNumber() != null) {
            patient.setEmergencyContactPhone(request.emergencyContactPhoneNumber());
        }
        try {
            return PatientProfileResponse.from(patientRepository.saveAndFlush(patient));
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "uq_benh_nhan_ma_his")) {
                throw new AppException(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS);
            }
            throw exception;
        }
    }

    /** ADMIN_LIST_STAFF - Lists staff joined with person and branch data. */
    @Override
    @Transactional(readOnly = true)
    public AdminPageResponse<AdminStaffResponse> listStaff(Long branchId, String keyword, int page, int pageSize) {
        if (branchId != null && !branchRepository.existsById(branchId))
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        var employees = employeeRepository.searchAdminEmployees(branchId, normalize(keyword),
                pageable(page, pageSize, "employeeId"));
        return pageResponse(employees, page, pageSize, AdminStaffResponse::from);
    }

    /** ADMIN_GET_STAFF - Returns staff and branch details. */
    @Override
    @Transactional(readOnly = true)
    public AdminStaffResponse getStaff(Long personId) {
        return AdminStaffResponse.from(employeeRepository.findById(personId)
                .orElseThrow(() -> new AppException(ErrorCode.EMPLOYEE_PROFILE_NOT_FOUND)));
    }

    /** ADMIN_UPDATE_STAFF - Changes the branch assigned to an existing staff profile. */
    @Override
    @Transactional
    public UpdatedAdminStaffResponse updateStaff(Long personId, UpdateAdminStaffRequest request) {
        if (request == null || request.branchId() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        Employee employee = employeeRepository.findById(personId)
                .orElseThrow(() -> new AppException(ErrorCode.EMPLOYEE_PROFILE_NOT_FOUND));
        Branch branch = branchRepository.findById(request.branchId())
                .orElseThrow(() -> new AppException(ErrorCode.BRANCH_NOT_FOUND));
        employee.setBranchId(branch.getBranchId());
        return UpdatedAdminStaffResponse.from(employeeRepository.saveAndFlush(employee), branch);
    }

    private void assertNotSelfOrLastActiveAdmin(UserAccount target, boolean disabling, Role targetRole) {
        if (!isAdminRole(target.getRole())) {
            return;
        }
        boolean demotingAdmin = targetRole != null && !isAdminRole(targetRole);
        if (!disabling && !demotingAdmin) {
            return;
        }
        if (org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication() != null) {
            Long callerUserId = SecurityUtils.getCurrentUserId();
            if (Objects.equals(callerUserId, target.getAccountId())) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT,
                        "Không thể tự khóa hoặc tự hạ quyền tài khoản quản trị đang đăng nhập");
            }
        }
        if (Boolean.TRUE.equals(target.getActive())
                && userAccountRepository.countByRole_NameIgnoreCaseAndActiveTrueAndAccountIdNot(
                        ADMIN_ROLE_NAME, target.getAccountId()) <= 0) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Không thể khóa hoặc hạ quyền quản trị viên hoạt động cuối cùng");
        }
    }

    private static boolean isAdminRole(Role role) {
        return role != null && role.getName() != null && ADMIN_ROLE_NAME.equalsIgnoreCase(role.getName().trim());
    }

    private Pageable pageable(int page, int pageSize, String sortProperty) {
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        return PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.ASC, sortProperty));
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private <S, T> AdminPageResponse<T> pageResponse(
            Page<S> source, int page, int pageSize, Function<S, T> mapper) {
        return new AdminPageResponse<>(source.map(mapper).getContent(), page, pageSize,
                source.getTotalElements(), source.getTotalPages());
    }

    /** ADMIN_CREATE_USER - Creates an account for an existing person without creating a new person record. */
    @Override
    @Transactional
    public CreatedUserResponse createUser(CreateUserRequest request) {
        if (request == null || request.personId() == null || request.roleId() == null
                || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        Person person = personRepository.findById(request.personId())
                .orElseThrow(() -> new AppException(ErrorCode.PERSON_NOT_FOUND));
        if (userAccountRepository.existsByPerson_PersonId(person.getPersonId())) {
            throw new AppException(ErrorCode.PERSON_ALREADY_HAS_USER_ACCOUNT);
        }

        Role role = roleRepository.findById(request.roleId())
                .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_FOUND));
        String username = request.username().trim();
        if (username.length() > 100 || userAccountRepository.existsByUsernameIgnoreCase(username)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tên đăng nhập không hợp lệ");
        }

        OffsetDateTime now = OffsetDateTime.now();
        UserAccount userAccount = UserAccount.builder()
                .person(person)
                .role(role)
                .username(username)
                .passwordHash(passwordEncoder.encode(request.password()))
                .active(request.isActive() == null || request.isActive())
                .createdAt(now)
                .updatedAt(now)
                .build();

        try {
            return CreatedUserResponse.from(userAccountRepository.saveAndFlush(userAccount));
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "uq_tai_khoan_nguoi")) {
                throw new AppException(ErrorCode.PERSON_ALREADY_HAS_USER_ACCOUNT);
            }
            if (hasConstraint(exception, "uq_tai_khoan_ten_dang_nhap")) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tên đăng nhập không hợp lệ");
            }
            throw exception;
        }
    }

    /** ADMIN_CREATE_PERSON - Creates a person record; its ID is database-generated, without creating an account or patient/staff profile. */
    @Override
    @Transactional
    public PersonProfileResponse createPerson(CreatePersonRequest request) {
        if (request == null || request.fullName() == null || request.fullName().isBlank()
                || request.phoneNumber() == null || request.phoneNumber().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        OffsetDateTime now = OffsetDateTime.now();
        Person person = Person.builder()
                .fullName(request.fullName().trim())
                .phoneNumber(request.phoneNumber())
                .birthDate(request.dateOfBirth())
                .gender(request.gender())
                .provinceCity(request.provinceCity())
                .communeWard(request.wardCommune())
                .streetAddress(request.streetAddress())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return PersonProfileResponse.from(personRepository.saveAndFlush(person));
    }

    /** ADMIN_CREATE_PATIENT - Creates a patient record for an existing person; the person ID is also the patient record's primary key. */
    @Override
    @Transactional
    public PatientProfileResponse createPatient(CreatePatientRequest request) {
        if (request == null || request.personId() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        Person person = personRepository.findById(request.personId())
                .orElseThrow(() -> new AppException(ErrorCode.PERSON_NOT_FOUND));
        if (patientRepository.existsById(person.getPersonId())) {
            throw new AppException(ErrorCode.PERSON_ALREADY_REGISTERED_AS_PATIENT);
        }

        String hisCode = trimToNull(request.hisCode());
        if (hisCode != null && patientRepository.existsByHisCode(hisCode)) {
            throw new AppException(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS);
        }

        Patient patient = Patient.builder()
                .person(person)
                .hisCode(hisCode)
                .occupation(request.occupation())
                .ethnicity(trimToNull(request.ethnicity()))
                .healthInsuranceNumber(trimToNull(request.healthInsuranceNumber()))
                .healthInsuranceValidUntil(request.healthInsuranceValidUntil())
                .emergencyContactNameAndAddress(trimToNull(request.emergencyContactNameAddress()))
                .emergencyContactPhone(trimToNull(request.emergencyContactPhone()))
                .build();
        try {
            return PatientProfileResponse.from(patientRepository.saveAndFlush(patient));
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "uq_benh_nhan_ma_his")) {
                throw new AppException(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS);
            }
            if (hasConstraint(exception, "pk_benh_nhan")) {
                throw new AppException(ErrorCode.PERSON_ALREADY_REGISTERED_AS_PATIENT);
            }
            throw exception;
        }
    }

    /** ADMIN_CREATE_STAFF - Creates a staff record for an existing person; create the user account separately with ADMIN_CREATE_USER. */
    @Override
    @Transactional
    public EmployeeProfileResponse createStaff(CreateStaffRequest request) {
        if (request == null || request.personId() == null || request.branchId() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        Person person = personRepository.findById(request.personId())
                .orElseThrow(() -> new AppException(ErrorCode.PERSON_NOT_FOUND));
        if (!branchRepository.existsById(request.branchId())) {
            throw new AppException(ErrorCode.BRANCH_NOT_FOUND);
        }
        if (employeeRepository.existsById(person.getPersonId())) {
            throw new AppException(ErrorCode.PERSON_ALREADY_REGISTERED_AS_EMPLOYEE);
        }

        Employee employee = Employee.builder()
                .person(person)
                .branchId(request.branchId())
                .build();
        try {
            return EmployeeProfileResponse.from(employeeRepository.saveAndFlush(employee));
        } catch (DataIntegrityViolationException exception) {
            if (hasConstraint(exception, "pk_nhan_vien")) {
                throw new AppException(ErrorCode.PERSON_ALREADY_REGISTERED_AS_EMPLOYEE);
            }
            throw exception;
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean hasConstraint(Throwable throwable, String constraintName) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(constraintName)) {
                return true;
            }
        }
        return false;
    }
}
