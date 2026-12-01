package com.example.drmayday.features.admin.config;

import com.example.drmayday.entity.Branch;
import com.example.drmayday.entity.Employee;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.EmployeeRepository;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.PermissionRepository;
import com.example.drmayday.repository.PersonRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatabaseSeederTest {

    private static final String ADMIN_PHONE = "0900000001";
    private static final String DOCTOR_PHONE = "0987654321";
    private static final String PATIENT_PHONE = "0912345678";

    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private BranchRepository branchRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PersonRepository personRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private PermissionRepository permissionRepository;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks
    private DatabaseSeeder databaseSeeder;

    private Branch defaultBranch;
    private Role doctorRole;

    @BeforeEach
    void setUp() {
        defaultBranch = new Branch();
        defaultBranch.setBranchId(10L);
        defaultBranch.setName("Phòng khám Đa khoa DrMayDay - Cơ sở chính");

        doctorRole = new Role(2L, "bac_si", "Bác sĩ", "Bác sĩ điều trị", OffsetDateTime.now(), OffsetDateTime.now());

        when(branchRepository.findFirstByOrderByBranchIdAsc()).thenReturn(Optional.of(defaultBranch));
        when(roleRepository.existsByName(any())).thenReturn(true);
        when(permissionRepository.findAll()).thenReturn(List.of(
                Permission.builder().name("manage_users_v1").build(),
                Permission.builder().name("manage_clinical").build()
        ));
        when(userAccountRepository.existsByUsername(ADMIN_PHONE)).thenReturn(true);
        when(userAccountRepository.existsByUsername(PATIENT_PHONE)).thenReturn(true);
        when(jdbcTemplate.queryForObject("SELECT count(*) FROM dacdiemsanphu", Integer.class)).thenReturn(3);
        when(jdbcTemplate.queryForObject("SELECT count(*) FROM phienkham", Integer.class)).thenReturn(2);
    }

    @Test
    @DisplayName("Creates default doctor account (0987654321 / Doctor@123) with Employee and bac_si role when absent")
    void run_createsDefaultDoctorAccountWithEmployeeAndBacSiRole() {
        when(userAccountRepository.existsByUsername(DOCTOR_PHONE)).thenReturn(false);
        when(personRepository.findByPhoneNumber(DOCTOR_PHONE)).thenReturn(Optional.empty());
        when(personRepository.save(any(Person.class))).thenAnswer(invocation -> {
            Person saved = invocation.getArgument(0);
            saved.setPersonId(202L);
            return saved;
        });
        when(employeeRepository.existsById(202L)).thenReturn(false);
        when(roleRepository.findByName("bac_si")).thenReturn(Optional.of(doctorRole));
        when(passwordEncoder.encode("Doctor@123")).thenReturn("encoded-doctor-pass");

        databaseSeeder.run();

        ArgumentCaptor<Person> personCaptor = ArgumentCaptor.forClass(Person.class);
        verify(personRepository).save(personCaptor.capture());
        Person savedPerson = personCaptor.getValue();
        assertThat(savedPerson.getPhoneNumber()).isEqualTo(DOCTOR_PHONE);
        assertThat(savedPerson.getGender()).isEqualTo("Nam");

        ArgumentCaptor<Employee> employeeCaptor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(employeeCaptor.capture());
        Employee savedEmployee = employeeCaptor.getValue();
        assertThat(savedEmployee.getBranchId()).isEqualTo(10L);
        assertThat(savedEmployee.getPerson()).isSameAs(savedPerson);

        verify(passwordEncoder).encode("Doctor@123");
        ArgumentCaptor<UserAccount> accountCaptor = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(accountCaptor.capture());
        UserAccount savedAccount = accountCaptor.getValue();
        assertThat(savedAccount.getUsername()).isEqualTo(DOCTOR_PHONE);
        assertThat(savedAccount.getPasswordHash()).isEqualTo("encoded-doctor-pass");
        assertThat(savedAccount.getRole()).isSameAs(doctorRole);
        assertThat(savedAccount.getActive()).isTrue();
    }

    @Test
    @DisplayName("Skips doctor creation when account 0987654321 already exists")
    void run_skipsDoctorCreationWhenAccountAlreadyExists() {
        when(userAccountRepository.existsByUsername(DOCTOR_PHONE)).thenReturn(true);

        databaseSeeder.run();

        verify(personRepository, never()).save(any(Person.class));
        verify(employeeRepository, never()).save(any(Employee.class));
        verify(userAccountRepository, never()).save(any(UserAccount.class));
    }
}
