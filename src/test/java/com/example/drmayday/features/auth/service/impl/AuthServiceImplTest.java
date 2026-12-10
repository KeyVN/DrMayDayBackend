package com.example.drmayday.features.auth.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.auth.config.AuthOtpProperties;
import com.example.drmayday.features.auth.config.AuthenticationProperties;
import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordResponse;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.RefreshTokenRequest;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.dto.SignupRequest;
import com.example.drmayday.features.auth.service.PasswordResetOtpSender;
import com.example.drmayday.features.auth.service.PasswordResetSmsSender;
import com.example.drmayday.features.security.JwtTokenProvider;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.PersonRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.repository.UserAccountRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String PHONE = "0912345678";
    private static final String RESET_TOKEN_KEY = "password-reset:token:42";
    private static final String AUTHORIZATION_HEADER = "Bearer access-token";
    private static final String OLD_PASSWORD_HASH = "encoded:old-password";
    private static final String NEW_PASSWORD_HASH = "encoded:new-password";

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private PersonRepository personRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private PasswordResetSmsSender passwordResetSmsSender;

    private final long resetTokenExpirationMinutes = 5L;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(
                userAccountRepository,
                personRepository,
                patientRepository,
                roleRepository,
                redisTemplate,
                passwordEncoder,
                jwtTokenProvider,
                passwordResetSmsSender,
                new AuthenticationProperties(resetTokenExpirationMinutes)
        );
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.increment(anyString())).thenReturn(1L);
        lenient().when(redisTemplate.expire(anyString(), any(Duration.class))).thenReturn(true);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("AUTH_SIGNUP")
    class SignupTests {

        @Test
        @DisplayName("[Happy Path] New patient phone creates Person, Patient, UserAccount and returns JWT")
        void signup_newPatientPhone_createsEntitiesAndReturnsJwt() {
            Role patientRole = Role.builder()
                    .roleId(4L)
                    .name("benh_nhan")
                    .displayName("Bệnh nhân")
                    .build();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(invocation -> {
                Person saved = invocation.getArgument(0);
                saved.setPersonId(10L);
                return saved;
            });
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(invocation -> {
                Patient saved = invocation.getArgument(0);
                saved.setPatientId(saved.getPerson().getPersonId());
                return saved;
            });
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded:Password@123");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
                UserAccount saved = invocation.getArgument(0);
                saved.setAccountId(20L);
                return saved;
            });
            when(jwtTokenProvider.generateToken(20L, 10L, PHONE, PHONE, "benh_nhan"))
                    .thenReturn("signup-jwt-token");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);

            LoginResponse response = authService.signup(new SignupRequest(
                    " " + PHONE + " ",
                    "optional@mail.com",
                    "Password@123",
                    "Password@123",
                    " Nguyễn Văn B ",
                    "PATIENT"
            ));

            assertEquals("signup-jwt-token", response.accessToken());
            assertEquals("Bearer", response.tokenType());
            assertEquals(3600L, response.expiresIn());
            assertEquals(20L, response.user().userId());
            assertEquals(10L, response.user().personId());
            assertEquals(PHONE, response.user().username());
            assertEquals("Nguyễn Văn B", response.user().fullName());
            assertEquals(PHONE, response.user().phoneNumber());
            assertEquals(4L, response.user().roleId());
            assertEquals("benh_nhan", response.user().roleName());
            assertEquals(true, response.user().active());

            ArgumentCaptor<Person> personCaptor = ArgumentCaptor.forClass(Person.class);
            verify(personRepository).saveAndFlush(personCaptor.capture());
            assertEquals("Nguyễn Văn B", personCaptor.getValue().getFullName());
            assertEquals(PHONE, personCaptor.getValue().getPhoneNumber());

            ArgumentCaptor<Patient> patientCaptor = ArgumentCaptor.forClass(Patient.class);
            verify(patientRepository).saveAndFlush(patientCaptor.capture());
            assertEquals(10L, patientCaptor.getValue().getPerson().getPersonId());

            ArgumentCaptor<UserAccount> accountCaptor = ArgumentCaptor.forClass(UserAccount.class);
            verify(userAccountRepository).saveAndFlush(accountCaptor.capture());
            assertEquals(PHONE, accountCaptor.getValue().getUsername());
            assertEquals("encoded:Password@123", accountCaptor.getValue().getPasswordHash());
            assertEquals("benh_nhan", accountCaptor.getValue().getRole().getName());
            assertEquals(true, accountCaptor.getValue().getActive());
        }

        @Test
        @DisplayName("[Alternate Path] Omitted role and confirm_password registers as patient")
        void signup_omittedRoleAndConfirmPassword_registersAsPatient() {
            Role patientRole = patientRole();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(invocation -> {
                Person saved = invocation.getArgument(0);
                saved.setPersonId(11L);
                return saved;
            });
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded:Password@123");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
                UserAccount saved = invocation.getArgument(0);
                saved.setAccountId(21L);
                return saved;
            });
            when(jwtTokenProvider.generateToken(21L, 11L, PHONE, PHONE, "benh_nhan"))
                    .thenReturn("signup-jwt-token");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);

            LoginResponse response = authService.signup(new SignupRequest(
                    PHONE, null, "Password@123", null, "Nguyễn Văn B", null));

            assertEquals("signup-jwt-token", response.accessToken());
            assertEquals("benh_nhan", response.user().roleName());
        }

        @Test
        @DisplayName("[Alternate Path] Existing Person without account or Patient creates missing Patient and attaches account")
        void signup_existingPersonWithoutAccountOrPatient_createsPatientAndAttachesAccount() {
            Person existingPerson = Person.builder()
                    .personId(15L)
                    .fullName("Hồ Sơ Quầy")
                    .phoneNumber(PHONE)
                    .build();
            Role patientRole = patientRole();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.of(existingPerson));
            when(userAccountRepository.existsByPerson_PersonId(15L)).thenReturn(false);
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(patientRepository.existsById(15L)).thenReturn(false);
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded:Password@123");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
                UserAccount saved = invocation.getArgument(0);
                saved.setAccountId(25L);
                return saved;
            });
            when(jwtTokenProvider.generateToken(25L, 15L, PHONE, PHONE, "benh_nhan"))
                    .thenReturn("existing-person-token");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);

            LoginResponse response = authService.signup(new SignupRequest(
                    PHONE, null, "Password@123", "Password@123", "Nguyễn Văn B", "BENH_NHAN"));

            assertEquals("existing-person-token", response.accessToken());
            assertEquals(15L, response.user().personId());
            assertEquals("Hồ Sơ Quầy", response.user().fullName());
            verify(personRepository, never()).saveAndFlush(any(Person.class));
            verify(patientRepository).saveAndFlush(any(Patient.class));
            verify(userAccountRepository).saveAndFlush(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Alternate Path] Existing Person and Patient without account attaches account without duplicate Patient")
        void signup_existingPersonAndPatientWithoutAccount_attachesAccountOnly() {
            Person existingPerson = Person.builder()
                    .personId(16L)
                    .fullName("Bệnh Nhân Cũ")
                    .phoneNumber(PHONE)
                    .build();
            Role patientRole = patientRole();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.of(existingPerson));
            when(userAccountRepository.existsByPerson_PersonId(16L)).thenReturn(false);
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(patientRepository.existsById(16L)).thenReturn(true);
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded:Password@123");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
                UserAccount saved = invocation.getArgument(0);
                saved.setAccountId(26L);
                return saved;
            });
            when(jwtTokenProvider.generateToken(26L, 16L, PHONE, PHONE, "benh_nhan"))
                    .thenReturn("existing-patient-token");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);

            LoginResponse response = authService.signup(new SignupRequest(
                    PHONE, null, "Password@123", "Password@123", "Bệnh Nhân Cũ", "PATIENT"));

            assertEquals("existing-patient-token", response.accessToken());
            verify(personRepository, never()).saveAndFlush(any(Person.class));
            verify(patientRepository, never()).saveAndFlush(any(Patient.class));
            verify(userAccountRepository).saveAndFlush(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Existing username by phone throws SLIDE_CONFLICT")
        void signup_existingUsernameByPhone_throwsSlideConflict() {
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(true);

            assertAppException(
                    ErrorCode.SLIDE_CONFLICT,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );

            verify(personRepository, never()).saveAndFlush(any(Person.class));
            verify(patientRepository, never()).saveAndFlush(any(Patient.class));
            verify(userAccountRepository, never()).saveAndFlush(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Existing UserAccount linked to phone number throws SLIDE_CONFLICT")
        void signup_existingAccountByPhoneNumber_throwsSlideConflict() {
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));

            assertAppException(
                    ErrorCode.SLIDE_CONFLICT,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );

            verify(personRepository, never()).saveAndFlush(any(Person.class));
            verify(patientRepository, never()).saveAndFlush(any(Patient.class));
            verify(userAccountRepository, never()).saveAndFlush(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Existing Person already has UserAccount throws SLIDE_CONFLICT")
        void signup_existingPersonAlreadyHasAccount_throwsSlideConflict() {
            Person existingPerson = Person.builder()
                    .personId(17L)
                    .fullName("Đã Có Tài Khoản")
                    .phoneNumber(PHONE)
                    .build();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.of(existingPerson));
            when(userAccountRepository.existsByPerson_PersonId(17L)).thenReturn(true);

            assertAppException(
                    ErrorCode.SLIDE_CONFLICT,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );

            verify(patientRepository, never()).saveAndFlush(any(Patient.class));
            verify(userAccountRepository, never()).saveAndFlush(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Mismatched confirm_password throws INVALID_PARAMETER_VALUE")
        void signup_mismatchedConfirmPassword_throwsInvalidParameterValue() {
            assertAppException(
                    ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "OtherPassword@123", "Nguyễn Văn B", "PATIENT"))
            );

            verify(userAccountRepository, never()).existsByUsernameIgnoreCase(anyString());
            verify(personRepository, never()).saveAndFlush(any(Person.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Disallowed DOCTOR or ADMIN role throws SLIDE_FORBIDDEN")
        void signup_disallowedRole_throwsSlideForbidden() {
            assertAppException(
                    ErrorCode.SLIDE_FORBIDDEN,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "BS Test", "DOCTOR"))
            );
            assertAppException(
                    ErrorCode.SLIDE_FORBIDDEN,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "Admin Test", "ADMIN"))
            );

            verify(userAccountRepository, never()).existsByUsernameIgnoreCase(anyString());
            verify(personRepository, never()).saveAndFlush(any(Person.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing patient role in database throws ROLE_NOT_FOUND")
        void signup_missingPatientRole_throwsRoleNotFound() {
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.empty());

            assertAppException(
                    ErrorCode.ROLE_NOT_FOUND,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );

            verify(personRepository, never()).saveAndFlush(any(Person.class));
            verify(patientRepository, never()).saveAndFlush(any(Patient.class));
            verify(userAccountRepository, never()).saveAndFlush(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent duplicate account constraint violation maps to SLIDE_CONFLICT")
        void signup_concurrentDuplicateConstraint_mapsToSlideConflict() {
            Role patientRole = patientRole();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(invocation -> {
                Person saved = invocation.getArgument(0);
                saved.setPersonId(18L);
                return saved;
            });
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded:Password@123");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate key violates uq_tai_khoan_ten_dang_nhap"));

            assertAppException(
                    ErrorCode.SLIDE_CONFLICT,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );
        }

        @Test
        @DisplayName("[Exception Path] Non-unique DataIntegrityViolationException propagates")
        void signup_nonUniqueDataIntegrityViolation_propagates() {
            Role patientRole = patientRole();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(invocation -> {
                Person saved = invocation.getArgument(0);
                saved.setPersonId(19L);
                return saved;
            });
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded:Password@123");
            DataIntegrityViolationException failure = new DataIntegrityViolationException("check constraint failed");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenThrow(failure);

            DataIntegrityViolationException thrown = assertThrows(
                    DataIntegrityViolationException.class,
                    () -> authService.signup(new SignupRequest(
                            PHONE, null, "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );

            assertEquals(failure, thrown);
        }

        private Role patientRole() {
            return Role.builder()
                    .roleId(4L)
                    .name("benh_nhan")
                    .displayName("Bệnh nhân")
                    .build();
        }
    }

    @Nested
    @DisplayName("AUTH_LOGIN")
    class LoginTests {

        @Test
        @DisplayName("[Happy Path] Login valid active account returns token and user info")
        void login_valid_active_account_returns_token_and_user_info() {
            UserAccount account = account(true);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account));
            when(passwordEncoder.matches("correct-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(jwtTokenProvider.generateToken(42L, 9L, "test-user", PHONE, "admin"))
                    .thenReturn("signed-token");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);

            LoginResponse response = authService.login(new LoginRequest(
                    " " + PHONE + " ", "correct-password"));

            assertEquals("signed-token", response.accessToken());
            assertEquals("Bearer", response.tokenType());
            assertEquals(3600L, response.expiresIn());
            assertEquals(42L, response.user().userId());
            assertEquals(9L, response.user().personId());
            assertEquals("test-user", response.user().username());
            assertEquals("Test User", response.user().fullName());
            assertEquals(PHONE, response.user().phoneNumber());
            assertEquals(7L, response.user().roleId());
            assertEquals("admin", response.user().roleName());
            assertEquals(true, response.user().active());
            verify(userAccountRepository).findByUsername(PHONE);
            verify(userAccountRepository).findByPerson_PhoneNumber(PHONE);
            verify(jwtTokenProvider).generateToken(42L, 9L, "test-user", PHONE, "admin");
        }

        @Test
        @DisplayName("[Alternate Path] Login username identifier issues token")
        void login_username_identifier_issues_token() {
            UserAccount account = account(true);
            when(userAccountRepository.findByUsername("test-user")).thenReturn(Optional.of(account));
            when(passwordEncoder.matches("correct-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(jwtTokenProvider.generateToken(42L, 9L, "test-user", PHONE, "admin"))
                    .thenReturn("signed-token");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);

            LoginResponse response = authService.login(new LoginRequest("test-user", "correct-password"));

            assertEquals("signed-token", response.accessToken());
            verify(userAccountRepository, never()).findByPerson_PhoneNumber(anyString());
        }

        @Test
        @DisplayName("[Unhappy Path] Login account not found throws generic authentication error")
        void login_account_not_found_throws_generic_authentication_error() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());

            assertAppException(
                    ErrorCode.PASSWORD_INCORRECT,
                    () -> authService.login(new LoginRequest(PHONE, "correct-password"))
            );

            verify(passwordEncoder, never()).matches(anyString(), anyString());
            verify(jwtTokenProvider, never()).generateToken(
                    any(Long.class), any(Long.class), anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("[Unhappy Path] Login inactive account throws password incorrect")
        void login_inactive_account_throws_password_incorrect() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(false)));

            assertAppException(
                    ErrorCode.PASSWORD_INCORRECT,
                    () -> authService.login(new LoginRequest(PHONE, "correct-password"))
            );

            verify(passwordEncoder, never()).matches(anyString(), anyString());
            verify(jwtTokenProvider, never()).generateToken(
                    any(Long.class), any(Long.class), anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("[Unhappy Path] Login incorrect password throws password incorrect")
        void login_incorrect_password_throws_password_incorrect() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("wrong-password", OLD_PASSWORD_HASH)).thenReturn(false);

            assertAppException(
                    ErrorCode.PASSWORD_INCORRECT,
                    () -> authService.login(new LoginRequest(PHONE, "wrong-password"))
            );

            verify(jwtTokenProvider, never()).generateToken(
                    any(Long.class), any(Long.class), anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("[Alternate Path] Login null active account throws password incorrect")
        void login_null_active_account_throws_password_incorrect() {
            UserAccount account = account(null);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account));

            assertAppException(
                    ErrorCode.PASSWORD_INCORRECT,
                    () -> authService.login(new LoginRequest(PHONE, "correct-password"))
            );

            verify(passwordEncoder, never()).matches(anyString(), anyString());
            verify(jwtTokenProvider, never()).generateToken(
                    any(Long.class), any(Long.class), anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("[Exception Path] Login repository throws propagates exception")
        void login_repository_throws_propagates_exception() {
            IllegalStateException failure = new IllegalStateException("repository unavailable");
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenThrow(failure);

            IllegalStateException thrown = assertThrows(
                    IllegalStateException.class,
                    () -> authService.login(new LoginRequest(PHONE, "correct-password"))
            );

            assertEquals(failure, thrown);
            verify(passwordEncoder, never()).matches(anyString(), anyString());
            verify(jwtTokenProvider, never()).generateToken(
                    any(Long.class), any(Long.class), anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("[Exception Path] Login password encoder throws propagates exception")
        void login_password_encoder_throws_propagates_exception() {
            IllegalStateException failure = new IllegalStateException("encoder unavailable");
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("password", OLD_PASSWORD_HASH)).thenThrow(failure);

            IllegalStateException thrown = assertThrows(
                    IllegalStateException.class,
                    () -> authService.login(new LoginRequest(PHONE, "password"))
            );

            assertEquals(failure, thrown);
            verify(jwtTokenProvider, never()).generateToken(
                    any(Long.class), any(Long.class), anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("[Exception Path] Login token provider throws propagates exception")
        void login_token_provider_throws_propagates_exception() {
            IllegalStateException failure = new IllegalStateException("token provider unavailable");
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(jwtTokenProvider.generateToken(42L, 9L, "test-user", PHONE, "admin")).thenThrow(failure);

            IllegalStateException thrown = assertThrows(
                    IllegalStateException.class,
                    () -> authService.login(new LoginRequest(PHONE, "password"))
            );

            assertEquals(failure, thrown);
        }
    }

    @Nested
    @DisplayName("AUTH_LOGOUT")
    class LogoutTests {

        @Test
        @DisplayName("[Happy Path] Logout valid authorization header invalidates token")
        void logout_valid_authorization_header_invalidates_token() {
            authService.logout(AUTHORIZATION_HEADER);

            verify(jwtTokenProvider).invalidateToken(AUTHORIZATION_HEADER);
        }

        @Test
        @DisplayName("[Unhappy Path] Logout missing authorization header rejects request")
        void logout_missing_authorization_header_rejects_request() {
            assertAppException(
                    ErrorCode.USER_NOT_AUTHENTICATED,
                    () -> authService.logout(null)
            );

            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Exception Path] Logout token provider throws propagates exception")
        void logout_token_provider_throws_propagates_exception() {
            IllegalArgumentException failure = new IllegalArgumentException("invalid token");
            doThrow(failure).when(jwtTokenProvider).invalidateToken(AUTHORIZATION_HEADER);

            IllegalArgumentException thrown = assertThrows(
                    IllegalArgumentException.class,
                    () -> authService.logout(AUTHORIZATION_HEADER)
            );

            assertEquals(failure, thrown);
        }
    }

    @Nested
    @DisplayName("AUTH_FORGOT_PASSWORD")
    class ForgotPasswordTests {

        @Test
        @DisplayName("[Happy Path] Forgot password existing account stores encoded code and sends sms")
        void forgotPassword_existing_account_stores_encoded_code_and_sends_sms() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(passwordEncoder.encode(anyString())).thenAnswer(invocation ->
                    "encoded:" + invocation.<String>getArgument(0));

            authService.forgotPassword(new ForgotPasswordRequest(" " + PHONE + " "));

            ArgumentCaptor<String> storedKey = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> storedValue = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<Duration> expiration = ArgumentCaptor.forClass(Duration.class);
            verify(valueOperations).set(storedKey.capture(), storedValue.capture(), expiration.capture());

            ArgumentCaptor<String> sentCode = ArgumentCaptor.forClass(String.class);
            verify(passwordResetSmsSender).send(eq(PHONE), sentCode.capture(), eq(resetTokenExpirationMinutes));
            assertEquals("password-reset:token:42", storedKey.getValue());
            assertTrue(sentCode.getValue().matches("[0-9]{6}"));
            assertEquals("encoded:" + sentCode.getValue(), storedValue.getValue());
            assertEquals(Duration.ofMinutes(resetTokenExpirationMinutes), expiration.getValue());
            verify(passwordEncoder).encode(sentCode.getValue());
        }

        @Test
        @DisplayName("[Alternate Path] Forgot password account not found returns without sending")
        void forgotPassword_account_not_found_returns_without_sending() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());

            authService.forgotPassword(new ForgotPasswordRequest(PHONE));

            verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
            verify(passwordResetSmsSender, never()).send(anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("[Unhappy Path] Forgot password rate limit exceeded throws too many requests")
        void forgotPassword_rate_limit_exceeded_throws_too_many_requests() {
            when(valueOperations.increment(anyString())).thenReturn(6L);

            assertAppException(
                    ErrorCode.PASSWORD_RESET_RATE_LIMIT_EXCEEDED,
                    () -> authService.forgotPassword(new ForgotPasswordRequest(PHONE))
            );

            verify(userAccountRepository, never()).findByPerson_PhoneNumber(anyString());
            verify(passwordResetSmsSender, never()).send(anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("[Exception Path] Forgot password repository throws propagates exception without side effects")
        void forgotPassword_repository_throws_propagates_exception_without_side_effects() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE))
                    .thenThrow(new IllegalStateException("database unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.forgotPassword(new ForgotPasswordRequest(PHONE))
            );

            verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
            verify(passwordResetSmsSender, never()).send(anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("[Exception Path] Forgot password password encoder throws does not write or send")
        void forgotPassword_password_encoder_throws_does_not_write_or_send() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.encode(anyString())).thenThrow(new IllegalStateException("encoder unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.forgotPassword(new ForgotPasswordRequest(PHONE))
            );

            verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
            verify(passwordResetSmsSender, never()).send(anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("[Exception Path] Forgot password redis write throws does not send sms")
        void forgotPassword_redis_write_throws_does_not_send_sms() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(passwordEncoder.encode(anyString())).thenReturn("encoded-code");
            doThrow(new IllegalStateException("redis unavailable"))
                    .when(valueOperations).set(anyString(), anyString(), any(Duration.class));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.forgotPassword(new ForgotPasswordRequest(PHONE))
            );

            verify(passwordResetSmsSender, never()).send(anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("[Exception Path] Forgot password sms sender throws propagates exception after redis write")
        void forgotPassword_sms_sender_throws_propagates_exception_after_redis_write() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account(true)));
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(passwordEncoder.encode(anyString())).thenReturn("encoded-code");
            IllegalStateException failure = new IllegalStateException("sms provider unavailable");
            doThrow(failure).when(passwordResetSmsSender)
                    .send(eq(PHONE), anyString(), eq(resetTokenExpirationMinutes));

            IllegalStateException thrown = assertThrows(
                    IllegalStateException.class,
                    () -> authService.forgotPassword(new ForgotPasswordRequest(PHONE))
            );

            assertEquals(failure, thrown);
            verify(valueOperations).set(
                    eq(RESET_TOKEN_KEY),
                    eq("encoded-code"),
                    eq(Duration.ofMinutes(resetTokenExpirationMinutes))
            );
        }
    }

    @Nested
    @DisplayName("AUTH_RESET_PASSWORD")
    class ResetPasswordTests {

        @Test
        @DisplayName("[Happy Path] Reset password valid code and matching passwords updates password and consumes code")
        void resetPassword_valid_code_and_matching_passwords_updates_password_and_consumes_code() {
            UserAccount account = account(true);
            stubResetPasswordAccount(account);
            stubValidResetCode();
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            when(redisTemplate.delete(RESET_TOKEN_KEY)).thenReturn(true);

            authService.resetPassword(new ResetPasswordRequest(
                    PHONE, "123456", "new-password", "new-password"));

            assertEquals(NEW_PASSWORD_HASH, account.getPasswordHash());
            InOrder order = inOrder(userAccountRepository, redisTemplate, jwtTokenProvider);
            order.verify(userAccountRepository).save(account);
            order.verify(redisTemplate).delete(RESET_TOKEN_KEY);
            order.verify(jwtTokenProvider).invalidateUserTokens(42L);
        }

        @Test
        @DisplayName("[Unhappy Path] Reset password account not found throws user account not found")
        void resetPassword_account_not_found_throws_user_account_not_found() {
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());

            assertAppException(
                    ErrorCode.PASSWORD_RESET_TOKEN_INVALID,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(redisTemplate, never()).opsForValue();
        }

        @Test
        @DisplayName("[Unhappy Path] Reset password missing code throws invalid token")
        void resetPassword_missing_code_throws_invalid_token() {
            UserAccount account = account(true);
            stubResetPasswordAccount(account);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(RESET_TOKEN_KEY)).thenReturn(null);

            assertAppException(
                    ErrorCode.PASSWORD_RESET_TOKEN_INVALID,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(redisTemplate, never()).delete(RESET_TOKEN_KEY);
            verify(jwtTokenProvider, never()).invalidateUserTokens(any(Long.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Reset password invalid code throws invalid token")
        void resetPassword_invalid_code_throws_invalid_token() {
            UserAccount account = account(true);
            stubResetPasswordAccount(account);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(RESET_TOKEN_KEY)).thenReturn("encoded:123456");
            when(passwordEncoder.matches("654321", "encoded:123456")).thenReturn(false);

            assertAppException(
                    ErrorCode.PASSWORD_RESET_TOKEN_INVALID,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "654321", "new-password", "new-password"))
            );

            verify(passwordEncoder, never()).encode(anyString());
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(redisTemplate, never()).delete(RESET_TOKEN_KEY);
            verify(jwtTokenProvider, never()).invalidateUserTokens(any(Long.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Reset password mismatched confirmation throws invalid parameter value")
        void resetPassword_mismatched_confirmation_throws_invalid_parameter_value() {
            UserAccount account = account(true);
            stubResetPasswordAccount(account);
            stubValidResetCode();

            assertAppException(
                    ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "different-password"))
            );

            verify(passwordEncoder, never()).encode(anyString());
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(redisTemplate, never()).delete(RESET_TOKEN_KEY);
            verify(jwtTokenProvider, never()).invalidateUserTokens(any(Long.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Reset password delete returns false throws invalid parameter value")
        void resetPassword_delete_returns_false_throws_invalid_parameter_value() {
            resetPassword_deleteReturnsFalseOrNull_throwsInvalidParameterValue(false);
        }

        @Test
        @DisplayName("[Unhappy Path] Reset password delete returns null throws invalid parameter value")
        void resetPassword_delete_returns_null_throws_invalid_parameter_value() {
            resetPassword_deleteReturnsFalseOrNull_throwsInvalidParameterValue(null);
        }

        @Test
        @DisplayName("[Exception Path] Reset password password encoder matches throws propagates exception")
        void resetPassword_password_encoder_matches_throws_propagates_exception() {
            stubResetPasswordAccount(account(true));
            when(valueOperations.get(RESET_TOKEN_KEY)).thenReturn("encoded:123456");
            when(passwordEncoder.matches("123456", "encoded:123456"))
                    .thenThrow(new IllegalStateException("encoder unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(passwordEncoder, never()).encode(anyString());
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(redisTemplate, never()).delete(RESET_TOKEN_KEY);
        }

        @Test
        @DisplayName("[Exception Path] Reset password redis read throws propagates exception")
        void resetPassword_redis_read_throws_propagates_exception() {
            stubResetPasswordAccount(account(true));
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(RESET_TOKEN_KEY)).thenThrow(new IllegalStateException("redis unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(userAccountRepository, never()).save(any(UserAccount.class));
        }

        @Test
        @DisplayName("[Exception Path] Reset password password encoder throws propagates exception")
        void resetPassword_password_encoder_throws_propagates_exception() {
            stubResetPasswordAccount(account(true));
            stubValidResetCode();
            when(passwordEncoder.encode("new-password"))
                    .thenThrow(new IllegalStateException("encoder unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(redisTemplate, never()).delete(RESET_TOKEN_KEY);
        }

        @Test
        @DisplayName("[Exception Path] Reset password repository save throws propagates exception")
        void resetPassword_repository_save_throws_propagates_exception() {
            UserAccount account = account(true);
            stubResetPasswordAccount(account);
            stubValidResetCode();
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            when(userAccountRepository.save(account))
                    .thenThrow(new IllegalStateException("database unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(redisTemplate, never()).delete(RESET_TOKEN_KEY);
            verify(jwtTokenProvider, never()).invalidateUserTokens(any(Long.class));
        }

        @Test
        @DisplayName("[Exception Path] Reset password redis delete throws propagates exception")
        void resetPassword_redis_delete_throws_propagates_exception() {
            stubResetPasswordAccount(account(true));
            stubValidResetCode();
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            when(redisTemplate.delete(RESET_TOKEN_KEY))
                    .thenThrow(new IllegalStateException("redis unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(userAccountRepository).save(any(UserAccount.class));
            verify(jwtTokenProvider, never()).invalidateUserTokens(any(Long.class));
        }

        @Test
        @DisplayName("[Exception Path] Reset password token invalidation throws propagates exception")
        void resetPassword_token_invalidation_throws_propagates_exception() {
            stubResetPasswordAccount(account(true));
            stubValidResetCode();
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            when(redisTemplate.delete(RESET_TOKEN_KEY)).thenReturn(true);
            doThrow(new IllegalStateException("token invalidation unavailable"))
                    .when(jwtTokenProvider).invalidateUserTokens(42L);

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.resetPassword(new ResetPasswordRequest(
                            PHONE, "123456", "new-password", "new-password"))
            );

            verify(userAccountRepository).save(any(UserAccount.class));
            verify(redisTemplate).delete(RESET_TOKEN_KEY);
        }
    }

    @Nested
    @DisplayName("AUTH_CHANGE_PASSWORD")
    class ChangePasswordTests {

        @Test
        @DisplayName("[Happy Path] Change password valid current password updates password and invalidates tokens")
        void changePassword_valid_current_password_updates_password_and_invalidates_tokens() {
            UserAccount account = account(true);
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account));
            when(passwordEncoder.matches("old-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);

            authService.changePassword(AUTHORIZATION_HEADER,
                    new ChangePasswordRequest("old-password", "new-password", "new-password"));

            assertEquals(NEW_PASSWORD_HASH, account.getPasswordHash());
            InOrder order = inOrder(userAccountRepository, jwtTokenProvider);
            order.verify(userAccountRepository).save(account);
            order.verify(jwtTokenProvider).invalidateToken(AUTHORIZATION_HEADER);
            order.verify(jwtTokenProvider).invalidateUserTokens(42L);
        }

        @Test
        @DisplayName("[Unhappy Path] Change password account not found throws user account not found")
        void changePassword_account_not_found_throws_user_account_not_found() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.empty());

            assertAppException(
                    ErrorCode.USER_ACCOUNT_NOT_FOUND,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(passwordEncoder, never()).matches(anyString(), anyString());
            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Unhappy Path] Change password incorrect current password throws password incorrect")
        void changePassword_incorrect_current_password_throws_password_incorrect() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("wrong-password", OLD_PASSWORD_HASH)).thenReturn(false);

            assertAppException(
                    ErrorCode.PASSWORD_INCORRECT,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("wrong-password", "new-password", "new-password"))
            );

            verify(passwordEncoder, never()).encode(anyString());
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Unhappy Path] Change password mismatched confirmation throws invalid parameter value")
        void changePassword_mismatched_confirmation_throws_invalid_parameter_value() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("old-password", OLD_PASSWORD_HASH)).thenReturn(true);

            assertAppException(
                    ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "different-password"))
            );

            verify(passwordEncoder, never()).encode(anyString());
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Alternate Path] Change password null security context throws user not authenticated")
        void changePassword_null_security_context_throws_user_not_authenticated() {
            SecurityContextHolder.clearContext();

            assertAppException(
                    ErrorCode.USER_NOT_AUTHENTICATED,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(userAccountRepository, never()).findById(any(Long.class));
        }

        @Test
        @DisplayName("[Exception Path] Change password repository lookup throws propagates exception")
        void changePassword_repository_lookup_throws_propagates_exception() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L))
                    .thenThrow(new IllegalStateException("database unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(passwordEncoder, never()).matches(anyString(), anyString());
            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Exception Path] Change password password encoder matches throws propagates exception")
        void changePassword_password_encoder_matches_throws_propagates_exception() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("old-password", OLD_PASSWORD_HASH))
                    .thenThrow(new IllegalStateException("encoder unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(passwordEncoder, never()).encode(anyString());
            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Exception Path] Change password password encoder throws propagates exception")
        void changePassword_password_encoder_throws_propagates_exception() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("old-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(passwordEncoder.encode("new-password"))
                    .thenThrow(new IllegalStateException("encoder unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(userAccountRepository, never()).save(any(UserAccount.class));
            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Exception Path] Change password repository save throws propagates exception")
        void changePassword_repository_save_throws_propagates_exception() {
            UserAccount account = account(true);
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account));
            when(passwordEncoder.matches("old-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            when(userAccountRepository.save(account))
                    .thenThrow(new IllegalStateException("database unavailable"));

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(jwtTokenProvider, never()).invalidateToken(anyString());
        }

        @Test
        @DisplayName("[Exception Path] Change password token invalidation throws skips user token invalidation")
        void changePassword_token_invalidation_throws_skips_user_token_invalidation() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("old-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            doThrow(new IllegalStateException("token invalidation unavailable"))
                    .when(jwtTokenProvider).invalidateToken(AUTHORIZATION_HEADER);

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(userAccountRepository).save(any(UserAccount.class));
            verify(jwtTokenProvider, never()).invalidateUserTokens(any(Long.class));
        }

        @Test
        @DisplayName("[Exception Path] Change password user token invalidation throws propagates exception")
        void changePassword_user_token_invalidation_throws_propagates_exception() {
            authenticateAs(42L);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account(true)));
            when(passwordEncoder.matches("old-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            doThrow(new IllegalStateException("user token invalidation unavailable"))
                    .when(jwtTokenProvider).invalidateUserTokens(42L);

            assertThrows(
                    IllegalStateException.class,
                    () -> authService.changePassword(AUTHORIZATION_HEADER,
                            new ChangePasswordRequest("old-password", "new-password", "new-password"))
            );

            verify(jwtTokenProvider).invalidateToken(AUTHORIZATION_HEADER);
        }
    }

    @Nested
    @DisplayName("EMAIL_AUTH_REFRESH_AND_OTP_FALLBACK")
    class EmailRefreshAndOtpFallbackTests {

        @Test
        @DisplayName("[Happy Path] Signup saves normalized email and returns refresh token and email in UserInfo")
        void signup_withEmail_persistsNormalizedEmailAndReturnsRefreshToken() {
            Role patientRole = Role.builder().roleId(4L).name("benh_nhan").displayName("Bệnh nhân").build();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByEmailIgnoreCase("patient@mail.com")).thenReturn(Optional.empty());
            when(userAccountRepository.findByPerson_EmailIgnoreCase("patient@mail.com")).thenReturn(Optional.empty());
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(inv -> {
                Person saved = inv.getArgument(0);
                saved.setPersonId(10L);
                return saved;
            });
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(inv -> inv.getArgument(0));
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded:Password@123");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(inv -> {
                UserAccount saved = inv.getArgument(0);
                saved.setAccountId(20L);
                return saved;
            });
            when(jwtTokenProvider.generateToken(20L, 10L, PHONE, PHONE, "benh_nhan")).thenReturn("access-123");
            when(jwtTokenProvider.generateRefreshToken(20L, 10L, PHONE, PHONE, "benh_nhan")).thenReturn("refresh-123");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);
            when(jwtTokenProvider.getRefreshTokenExpirationSeconds()).thenReturn(604800L);

            LoginResponse response = authService.signup(new SignupRequest(
                    PHONE, "  Patient@Mail.COM  ", "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"));

            assertEquals("access-123", response.accessToken());
            assertEquals("refresh-123", response.refreshToken());
            assertEquals(604800L, response.refreshExpiresIn());
            assertEquals("patient@mail.com", response.user().email());

            ArgumentCaptor<Person> personCaptor = ArgumentCaptor.forClass(Person.class);
            verify(personRepository).saveAndFlush(personCaptor.capture());
            assertEquals("patient@mail.com", personCaptor.getValue().getEmail());
        }

        @Test
        @DisplayName("[Alternate Path] Signup with blank email normalizes to null without checking duplicate")
        void signup_blankEmail_normalizesToNull() {
            Role patientRole = Role.builder().roleId(4L).name("benh_nhan").build();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(roleRepository.findByName("benh_nhan")).thenReturn(Optional.of(patientRole));
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(inv -> {
                Person saved = inv.getArgument(0);
                saved.setPersonId(10L);
                return saved;
            });
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(inv -> inv.getArgument(0));
            when(passwordEncoder.encode("Password@123")).thenReturn("encoded");
            when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(inv -> {
                UserAccount saved = inv.getArgument(0);
                saved.setAccountId(20L);
                return saved;
            });
            when(jwtTokenProvider.generateToken(20L, 10L, PHONE, PHONE, "benh_nhan")).thenReturn("access-123");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);

            LoginResponse response = authService.signup(new SignupRequest(
                    PHONE, "   ", "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"));

            assertNull(response.user().email());
            verify(personRepository, never()).findByEmailIgnoreCase(anyString());
            ArgumentCaptor<Person> personCaptor = ArgumentCaptor.forClass(Person.class);
            verify(personRepository).saveAndFlush(personCaptor.capture());
            assertNull(personCaptor.getValue().getEmail());
        }

        @Test
        @DisplayName("[Unhappy Path] Signup with invalid email format throws INVALID_PARAMETER_VALUE")
        void signup_invalidEmailFormat_throwsInvalidParameterValue() {
            assertAppException(
                    ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> authService.signup(new SignupRequest(
                            PHONE, "not-an-email", "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );
            verify(personRepository, never()).saveAndFlush(any(Person.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Signup with duplicate email throws SLIDE_CONFLICT")
        void signup_duplicateEmail_throwsSlideConflict() {
            Person otherPerson = Person.builder().personId(99L).phoneNumber("0999999999").email("taken@mail.com").build();
            when(userAccountRepository.existsByUsernameIgnoreCase(PHONE)).thenReturn(false);
            when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());
            when(personRepository.findByEmailIgnoreCase("taken@mail.com")).thenReturn(Optional.of(otherPerson));

            assertAppException(
                    ErrorCode.SLIDE_CONFLICT,
                    () -> authService.signup(new SignupRequest(
                            PHONE, "taken@mail.com", "Password@123", "Password@123", "Nguyễn Văn B", "PATIENT"))
            );
            verify(personRepository, never()).saveAndFlush(any(Person.class));
        }

        @Test
        @DisplayName("[Happy Path] Login with email identifier finds account and returns refresh token and email")
        void login_emailIdentifier_findsAccountAndReturnsTokens() {
            UserAccount account = account(true);
            account.getPerson().setEmail("user@mail.com");
            when(userAccountRepository.findByUsername("user@mail.com")).thenReturn(Optional.empty());
            when(userAccountRepository.findByPerson_EmailIgnoreCase("user@mail.com")).thenReturn(Optional.of(account));
            when(passwordEncoder.matches("correct-password", OLD_PASSWORD_HASH)).thenReturn(true);
            when(jwtTokenProvider.generateToken(42L, 9L, "test-user", PHONE, "admin")).thenReturn("access-new");
            when(jwtTokenProvider.generateRefreshToken(42L, 9L, "test-user", PHONE, "admin")).thenReturn("refresh-new");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);
            when(jwtTokenProvider.getRefreshTokenExpirationSeconds()).thenReturn(604800L);

            LoginResponse response = authService.login(new LoginRequest("user@mail.com", "correct-password"));

            assertEquals("access-new", response.accessToken());
            assertEquals("refresh-new", response.refreshToken());
            assertEquals(604800L, response.refreshExpiresIn());
            assertEquals("user@mail.com", response.user().email());
            verify(userAccountRepository, never()).findByPerson_PhoneNumber(anyString());
        }

        @Test
        @DisplayName("[Happy Path] refreshToken validates, revokes old refresh token, and issues rotated pair")
        void refreshToken_valid_rotatesAndIssuesNewPair() {
            UserAccount account = account(true);
            account.getPerson().setEmail("user@mail.com");
            Claims claims = mock(Claims.class);
            when(claims.getSubject()).thenReturn("42");
            when(jwtTokenProvider.validateRefreshToken("old-refresh")).thenReturn(claims);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account));
            when(jwtTokenProvider.generateToken(42L, 9L, "test-user", PHONE, "admin")).thenReturn("new-access");
            when(jwtTokenProvider.generateRefreshToken(42L, 9L, "test-user", PHONE, "admin")).thenReturn("new-refresh");
            when(jwtTokenProvider.getAccessTokenExpirationSeconds()).thenReturn(3600L);
            when(jwtTokenProvider.getRefreshTokenExpirationSeconds()).thenReturn(604800L);

            LoginResponse response = authService.refreshToken(new RefreshTokenRequest("old-refresh"));

            assertEquals("new-access", response.accessToken());
            assertEquals("new-refresh", response.refreshToken());
            assertEquals(604800L, response.refreshExpiresIn());
            assertEquals("user@mail.com", response.user().email());
            InOrder order = inOrder(jwtTokenProvider);
            order.verify(jwtTokenProvider).validateRefreshToken("old-refresh");
            order.verify(jwtTokenProvider).revokeRefreshToken("old-refresh");
            order.verify(jwtTokenProvider).generateToken(42L, 9L, "test-user", PHONE, "admin");
            order.verify(jwtTokenProvider).generateRefreshToken(42L, 9L, "test-user", PHONE, "admin");
        }

        @Test
        @DisplayName("[Unhappy Path] refreshToken for inactive user throws TOKEN_INVALID without revoking or issuing")
        void refreshToken_inactiveAccount_throwsTokenInvalid() {
            Claims claims = mock(Claims.class);
            when(claims.getSubject()).thenReturn("42");
            when(jwtTokenProvider.validateRefreshToken("old-refresh")).thenReturn(claims);
            when(userAccountRepository.findById(42L)).thenReturn(Optional.of(account(false)));

            assertAppException(
                    ErrorCode.TOKEN_INVALID,
                    () -> authService.refreshToken(new RefreshTokenRequest("old-refresh"))
            );
            verify(jwtTokenProvider, never()).revokeRefreshToken(anyString());
            verify(jwtTokenProvider, never()).generateRefreshToken(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("[Happy Path] logout with both access and refresh tokens revokes both")
        void logout_withAccessAndRefreshToken_revokesBoth() {
            authService.logout(AUTHORIZATION_HEADER, "refresh-token-1");

            verify(jwtTokenProvider).invalidateToken(AUTHORIZATION_HEADER);
            verify(jwtTokenProvider).revokeRefreshToken("refresh-token-1");
        }

        @Test
        @DisplayName("[Alternate Path] logout with only refresh token revokes refresh token")
        void logout_onlyRefreshToken_revokesRefreshToken() {
            authService.logout(null, "refresh-token-1");

            verify(jwtTokenProvider, never()).invalidateToken(anyString());
            verify(jwtTokenProvider).revokeRefreshToken("refresh-token-1");
        }

        @Test
        @DisplayName("[Happy Path] forgotPassword by email exposes dev_otp only in dev/local when flag enabled")
        void forgotPassword_byEmail_exposesDevOtpOnlyInNonProdWhenFlagTrue() {
            PasswordResetOtpSender otpSender = mock(PasswordResetOtpSender.class);
            MockEnvironment devEnv = new MockEnvironment();
            devEnv.setActiveProfiles("dev");
            AuthServiceImpl devAuthService = new AuthServiceImpl(
                    userAccountRepository, personRepository, patientRepository, roleRepository,
                    redisTemplate, passwordEncoder, jwtTokenProvider, otpSender,
                    new AuthenticationProperties(resetTokenExpirationMinutes),
                    new AuthOtpProperties("log", true),
                    devEnv
            );
            UserAccount account = account(true);
            account.getPerson().setEmail("user@mail.com");
            when(userAccountRepository.findByPerson_EmailIgnoreCase("user@mail.com")).thenReturn(Optional.of(account));
            when(passwordEncoder.encode(anyString())).thenReturn("encoded-otp");

            ForgotPasswordResponse devResponse = devAuthService.forgotPassword(new ForgotPasswordRequest(null, " User@Mail.COM "));

            assertNotNull(devResponse);
            assertTrue(devResponse.devOtp().matches("[0-9]{6}"));
            verify(otpSender).send(eq(account), eq(devResponse.devOtp()), eq(resetTokenExpirationMinutes), eq(true));

            MockEnvironment prodEnv = new MockEnvironment();
            prodEnv.setActiveProfiles("prod");
            AuthServiceImpl prodAuthService = new AuthServiceImpl(
                    userAccountRepository, personRepository, patientRepository, roleRepository,
                    redisTemplate, passwordEncoder, jwtTokenProvider, otpSender,
                    new AuthenticationProperties(resetTokenExpirationMinutes),
                    new AuthOtpProperties("log", true),
                    prodEnv
            );

            ForgotPasswordResponse prodResponse = prodAuthService.forgotPassword(new ForgotPasswordRequest(null, "user@mail.com"));
            assertNull(prodResponse);
        }

        @Test
        @DisplayName("[Happy Path] resetPassword by email resets password and invalidates all user tokens")
        void resetPassword_byEmail_resetsPasswordAndInvalidatesUserTokens() {
            UserAccount account = account(true);
            account.getPerson().setEmail("user@mail.com");
            when(userAccountRepository.findByPerson_EmailIgnoreCase("user@mail.com")).thenReturn(Optional.of(account));
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            stubValidResetCode();
            when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
            when(redisTemplate.delete(RESET_TOKEN_KEY)).thenReturn(true);

            authService.resetPassword(new ResetPasswordRequest(
                    null, "user@mail.com", "123456", "new-password", "new-password"));

            assertEquals(NEW_PASSWORD_HASH, account.getPasswordHash());
            verify(userAccountRepository).save(account);
            verify(redisTemplate).delete(RESET_TOKEN_KEY);
            verify(jwtTokenProvider).invalidateUserTokens(42L);
        }
    }

    private void resetPassword_deleteReturnsFalseOrNull_throwsInvalidParameterValue(Boolean deleteResult) {
        UserAccount account = account(true);
        stubResetPasswordAccount(account);
        stubValidResetCode();
        when(passwordEncoder.encode("new-password")).thenReturn(NEW_PASSWORD_HASH);
        when(redisTemplate.delete(RESET_TOKEN_KEY)).thenReturn(deleteResult);

        assertAppException(
                ErrorCode.INVALID_PARAMETER_VALUE,
                () -> authService.resetPassword(new ResetPasswordRequest(
                        PHONE, "123456", "new-password", "new-password"))
        );

        verify(userAccountRepository).save(account);
        verify(jwtTokenProvider, never()).invalidateUserTokens(any(Long.class));
    }

    private void stubResetPasswordAccount(UserAccount account) {
        when(userAccountRepository.findByPerson_PhoneNumber(PHONE)).thenReturn(Optional.of(account));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    private void stubValidResetCode() {
        when(valueOperations.get(RESET_TOKEN_KEY)).thenReturn("encoded:123456");
        when(passwordEncoder.matches("123456", "encoded:123456")).thenReturn(true);
    }

    private void authenticateAs(Long userId) {
        UserPrincipal principal = UserPrincipal.create(userId, PHONE, "admin");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    private UserAccount account(Boolean active) {
        Person person = Person.builder()
                .personId(9L)
                .fullName("Test User")
                .phoneNumber(PHONE)
                .build();
        Role role = Role.builder()
                .roleId(7L)
                .name("admin")
                .build();
        return UserAccount.builder()
                .accountId(42L)
                .person(person)
                .role(role)
                .username("test-user")
                .active(active)
                .passwordHash(OLD_PASSWORD_HASH)
                .build();
    }

    private AppException assertAppException(ErrorCode expectedCode, Executable action) {
        AppException exception = assertThrows(AppException.class, action);
        assertEquals(expectedCode, exception.getErrorCode());
        assertNotNull(exception.getMessage());
        return exception;
    }
}
