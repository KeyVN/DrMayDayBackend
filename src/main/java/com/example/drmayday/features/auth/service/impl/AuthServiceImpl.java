package com.example.drmayday.features.auth.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.auth.config.AuthOtpProperties;
import com.example.drmayday.features.auth.config.AuthenticationProperties;
import com.example.drmayday.features.auth.dto.AuthValidation;
import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordResponse;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.RefreshTokenRequest;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.dto.SignupRequest;
import com.example.drmayday.features.auth.service.AuthService;
import com.example.drmayday.features.auth.service.PasswordResetOtpSender;
import com.example.drmayday.features.auth.service.PasswordResetSmsSender;
import com.example.drmayday.features.security.JwtTokenProvider;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.PersonRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.repository.UserAccountRepository;
import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String PASSWORD_RESET_TOKEN_KEY_PREFIX = "password-reset:token:";
    private static final String PASSWORD_RESET_ATTEMPTS_KEY_PREFIX = "password-reset:attempts:";
    private static final String PASSWORD_RESET_RATE_LIMIT_KEY_PREFIX = "password-reset:rate:";
    private static final int PASSWORD_RESET_MAX_REQUESTS = 5;
    private static final int PASSWORD_RESET_MAX_FAILED_ATTEMPTS = 5;
    private static final Duration PASSWORD_RESET_RATE_LIMIT_WINDOW = Duration.ofMinutes(15);
    private static final Pattern PHONE_NUMBER_PATTERN = Pattern.compile("^0[0-9]{9}$");
    private static final String PATIENT_ROLE_NAME = "benh_nhan";
    private static final Set<String> PATIENT_ROLE_ALIASES = Set.of("PATIENT", "BENH_NHAN", "BENHNHAN");

    private final UserAccountRepository userAccountRepository;
    private final PersonRepository personRepository;
    private final PatientRepository patientRepository;
    private final RoleRepository roleRepository;
    private final StringRedisTemplate redisTemplate;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordResetOtpSender passwordResetOtpSender;
    private final long passwordResetTokenExpirationMinutes;
    private final AuthOtpProperties authOtpProperties;
    private final Environment environment;

    public AuthServiceImpl(UserAccountRepository userAccountRepository,
                           PersonRepository personRepository,
                           PatientRepository patientRepository,
                           RoleRepository roleRepository,
                           StringRedisTemplate redisTemplate,
                           PasswordEncoder passwordEncoder,
                           JwtTokenProvider jwtTokenProvider,
                           PasswordResetSmsSender passwordResetSmsSender,
                           AuthenticationProperties authenticationProperties) {
        this(
                userAccountRepository,
                personRepository,
                patientRepository,
                roleRepository,
                redisTemplate,
                passwordEncoder,
                jwtTokenProvider,
                (account, code, expirationMinutes) -> passwordResetSmsSender.send(
                        account.getPerson().getPhoneNumber(), code, expirationMinutes),
                authenticationProperties,
                new AuthOtpProperties("log", false),
                null
        );
    }

    @Autowired
    public AuthServiceImpl(UserAccountRepository userAccountRepository,
                           PersonRepository personRepository,
                           PatientRepository patientRepository,
                           RoleRepository roleRepository,
                           StringRedisTemplate redisTemplate,
                           PasswordEncoder passwordEncoder,
                           JwtTokenProvider jwtTokenProvider,
                           PasswordResetOtpSender passwordResetOtpSender,
                           AuthenticationProperties authenticationProperties,
                           AuthOtpProperties authOtpProperties,
                           Environment environment) {
        this.userAccountRepository = userAccountRepository;
        this.personRepository = personRepository;
        this.patientRepository = patientRepository;
        this.roleRepository = roleRepository;
        this.redisTemplate = redisTemplate;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordResetOtpSender = passwordResetOtpSender;
        this.passwordResetTokenExpirationMinutes = authenticationProperties.passwordResetTokenExpirationMinutes();
        this.authOtpProperties = authOtpProperties != null ? authOtpProperties : new AuthOtpProperties("log", false);
        this.environment = environment;
    }

    /**
     * AUTH_SIGNUP - Registers a patient account in one transaction and issues JWT access and refresh tokens.
     */
    @Override
    @Transactional
    public LoginResponse signup(SignupRequest request) {
        validatePatientSignupRole(request.role());
        if (request.confirmPassword() != null && !request.password().equals(request.confirmPassword())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mật khẩu và mật khẩu xác nhận không khớp");
        }

        String phone = request.phone().trim();
        String fullName = request.fullName().trim();
        String email = AuthValidation.normalizeOptionalEmail(request.email());
        if (email != null && !AuthValidation.isValidEmailFormat(email)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Định dạng email không hợp lệ");
        }

        if (userAccountRepository.existsByUsernameIgnoreCase(phone)
                || !userAccountRepository.findAllByPerson_PhoneNumber(phone).isEmpty()
                || personRepository.existsByPhoneNumber(phone)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Số điện thoại đã được đăng ký tài khoản");
        }

        if (email != null && (personRepository.existsByEmailIgnoreCase(email)
                || userAccountRepository.findByPerson_EmailIgnoreCase(email).isPresent())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Email đã được đăng ký tài khoản");
        }

        Role patientRole = roleRepository.findByName(PATIENT_ROLE_NAME)
                .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_FOUND));

        OffsetDateTime now = OffsetDateTime.now();
        Person person = saveSignupPerson(Person.builder()
                .fullName(fullName)
                .phoneNumber(phone)
                .email(email)
                .createdAt(now)
                .updatedAt(now)
                .build());

        patientRepository.saveAndFlush(Patient.builder()
                .person(person)
                .build());

        UserAccount savedAccount = saveSignupAccount(UserAccount.builder()
                .person(person)
                .role(patientRole)
                .username(phone)
                .passwordHash(passwordEncoder.encode(request.password()))
                .active(true)
                .createdAt(now)
                .updatedAt(now)
                .build());

        return buildLoginResponse(savedAccount);
    }

    private Person saveSignupPerson(Person person) {
        try {
            return personRepository.saveAndFlush(person);
        } catch (DataIntegrityViolationException exception) {
            if (isAccountUniqueConstraintViolation(exception)) {
                String message = isEmailConstraintViolation(exception)
                        ? "Email đã được đăng ký tài khoản"
                        : "Số điện thoại đã được đăng ký tài khoản";
                throw new AppException(ErrorCode.SLIDE_CONFLICT, message);
            }
            throw exception;
        }
    }

    private void validatePatientSignupRole(String role) {
        if (role == null || role.isBlank()) {
            return;
        }
        String normalizedRole = role.trim().toUpperCase(Locale.ROOT);
        if (!PATIENT_ROLE_ALIASES.contains(normalizedRole)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN, "Chỉ cho phép đăng ký tài khoản bệnh nhân");
        }
    }

    private UserAccount saveSignupAccount(UserAccount account) {
        try {
            return userAccountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            if (isAccountUniqueConstraintViolation(exception)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT, "Số điện thoại đã được đăng ký tài khoản");
            }
            throw exception;
        }
    }

    private boolean isAccountUniqueConstraintViolation(Throwable throwable) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message == null) {
                continue;
            }
            String lower = message.toLowerCase(Locale.ROOT);
            if (lower.contains("uq_tai_khoan_nguoi")
                    || lower.contains("uq_tai_khoan_ten_dang_nhap")
                    || lower.contains("uq_nguoi_email_lower")
                    || lower.contains("duplicate key")
                    || lower.contains("unique constraint")
                    || lower.contains("violates unique")
                    || (lower.contains("unique") && lower.contains("constraint"))) {
                return true;
            }
        }
        return false;
    }

    private boolean isEmailConstraintViolation(Throwable throwable) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains("uq_nguoi_email_lower")) {
                return true;
            }
        }
        return false;
    }

    /**
     * AUTH_LOGIN - Accepts a username, phone number, or email and password, verifies an active account, and issues tokens.
     */
    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String loginIdentifier = request.loginIdentifier().trim();
        Optional<UserAccount> accountResult = userAccountRepository.findByUsernameIgnoreCase(loginIdentifier);
        if (accountResult.isEmpty() && PHONE_NUMBER_PATTERN.matcher(loginIdentifier).matches()) {
            accountResult = findSingleAccountByPersonPhone(loginIdentifier);
        }
        if (accountResult.isEmpty() && loginIdentifier.contains("@")) {
            accountResult = userAccountRepository.findByPerson_EmailIgnoreCase(loginIdentifier);
        }
        UserAccount account = accountResult
                .orElseThrow(() -> new AppException(ErrorCode.PASSWORD_INCORRECT));

        if (!Boolean.TRUE.equals(account.getActive())
                || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new AppException(ErrorCode.PASSWORD_INCORRECT);
        }

        return buildLoginResponse(account);
    }

    /**
     * AUTH_REFRESH - Validates and rotates a refresh token, issuing a new access and refresh token pair.
     */
    @Override
    @Transactional(readOnly = true)
    public LoginResponse refreshToken(RefreshTokenRequest request) {
        Claims claims = jwtTokenProvider.consumeRefreshToken(request.refreshToken());
        Long userId = parseUserIdClaim(claims);
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.TOKEN_INVALID));
        if (!Boolean.TRUE.equals(account.getActive())) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        return buildLoginResponse(account);
    }

    private Long parseUserIdClaim(Claims claims) {
        if (claims == null || claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
        try {
            return Long.parseLong(claims.getSubject());
        } catch (NumberFormatException ex) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
    }

    private LoginResponse buildLoginResponse(UserAccount account) {
        String phoneNumber = account.getPerson().getPhoneNumber();
        String email = account.getPerson().getEmail();
        String roleName = account.getRole().getName();
        String token = jwtTokenProvider.generateToken(
                account.getAccountId(),
                account.getPerson().getPersonId(),
                account.getUsername(),
                phoneNumber,
                roleName
        );
        String refreshToken = jwtTokenProvider.generateRefreshToken(
                account.getAccountId(),
                account.getPerson().getPersonId(),
                account.getUsername(),
                phoneNumber,
                roleName
        );
        Long refreshExpiresIn = refreshToken != null ? jwtTokenProvider.getRefreshTokenExpirationSeconds() : null;
        LoginResponse.UserInfo userInfo = new LoginResponse.UserInfo(
                account.getAccountId(),
                account.getPerson().getPersonId(),
                account.getUsername(),
                account.getPerson().getFullName(),
                phoneNumber,
                email,
                account.getRole().getRoleId(),
                roleName,
                account.getActive()
        );
        return new LoginResponse(
                token,
                refreshToken,
                "Bearer",
                jwtTokenProvider.getAccessTokenExpirationSeconds(),
                refreshExpiresIn,
                userInfo
        );
    }

    /**
     * AUTH_LOGOUT - Invalidates the supplied bearer token.
     */
    @Override
    @Transactional
    public void logout(String authorizationHeader) {
        logout(authorizationHeader, null);
    }

    /**
     * AUTH_LOGOUT - Invalidates the supplied bearer token and optional refresh token.
     */
    @Override
    @Transactional
    public void logout(String authorizationHeader, String refreshToken) {
        boolean hasAccessToken = authorizationHeader != null && !authorizationHeader.isBlank();
        boolean hasRefreshToken = refreshToken != null && !refreshToken.isBlank();
        if (!hasAccessToken && !hasRefreshToken) {
            throw new AppException(ErrorCode.USER_NOT_AUTHENTICATED);
        }
        if (hasRefreshToken) {
            jwtTokenProvider.revokeRefreshToken(refreshToken);
        }
        if (hasAccessToken) {
            try {
                jwtTokenProvider.invalidateToken(authorizationHeader);
            } catch (AppException ex) {
                if (hasRefreshToken && ex.getErrorCode() == ErrorCode.TOKEN_EXPIRED) {
                    log.debug("Access token already expired during logout; refresh token was still revoked.");
                } else {
                    throw ex;
                }
            }
        }
    }

    /**
     * AUTH_FORGOT_PASSWORD - Starts recovery for a 10-digit phone number or email, sends a code without revealing account existence, and limits requests to five per 15 minutes.
     */
    @Override
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        RecoveryTarget target = resolveRecoveryTarget(request.phoneNumber(), request.email());
        enforcePasswordResetRateLimit(target.identifier());
        Optional<UserAccount> accountResult = target.byPhone()
                ? findSingleAccountByPhone(target.identifier())
                : userAccountRepository.findByPerson_EmailIgnoreCase(target.identifier());
        if (accountResult.isEmpty() || !Boolean.TRUE.equals(accountResult.get().getActive())) {
            return null;
        }
        UserAccount account = accountResult.get();

        String code = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        redisTemplate.opsForValue().set(
                PASSWORD_RESET_TOKEN_KEY_PREFIX + account.getAccountId(),
                passwordEncoder.encode(code),
                Duration.ofMinutes(passwordResetTokenExpirationMinutes)
        );
        redisTemplate.delete(PASSWORD_RESET_ATTEMPTS_KEY_PREFIX + account.getAccountId());

        if (target.byPhone()) {
            passwordResetOtpSender.send(account, code, passwordResetTokenExpirationMinutes);
        } else {
            passwordResetOtpSender.send(account, code, passwordResetTokenExpirationMinutes, true);
        }
        return shouldExposeDevOtp() ? new ForgotPasswordResponse(code) : null;
    }

    /**
     * AUTH_RESET_PASSWORD - Validates a one-time reset token and updates the password for the associated account.
     */
    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        RecoveryTarget target = resolveRecoveryTarget(request.phoneNumber(), request.email());
        Optional<UserAccount> accountResult = target.byPhone()
                ? findSingleAccountByPhone(target.identifier())
                : userAccountRepository.findByPerson_EmailIgnoreCase(target.identifier());
        UserAccount account = accountResult
                .orElseThrow(() -> new AppException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID));
        if (!Boolean.TRUE.equals(account.getActive())) {
            throw new AppException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }

        String resetTokenKey = PASSWORD_RESET_TOKEN_KEY_PREFIX + account.getAccountId();
        String encodedResetToken = redisTemplate.opsForValue().get(resetTokenKey);
        if (encodedResetToken == null) {
            throw new AppException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }
        if (!passwordEncoder.matches(request.resetToken(), encodedResetToken)) {
            recordFailedResetAttempt(account.getAccountId(), resetTokenKey);
            throw new AppException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mật khẩu mới và mật khẩu xác nhận không khớp");
        }

        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userAccountRepository.save(account);
        if (!Boolean.TRUE.equals(redisTemplate.delete(resetTokenKey))) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Không thể xóa mã xác thực");
        }
        redisTemplate.delete(PASSWORD_RESET_ATTEMPTS_KEY_PREFIX + account.getAccountId());
        jwtTokenProvider.invalidateUserTokens(account.getAccountId());
    }

    private Optional<UserAccount> findSingleAccountByPhone(String phone) {
        Optional<UserAccount> byUsername = userAccountRepository.findByUsernameIgnoreCase(phone);
        if (byUsername.isPresent()) {
            return byUsername;
        }
        return findSingleAccountByPersonPhone(phone);
    }

    private Optional<UserAccount> findSingleAccountByPersonPhone(String phone) {
        List<UserAccount> matches = userAccountRepository.findAllByPerson_PhoneNumber(phone);
        if (matches.size() == 1) {
            return Optional.of(matches.get(0));
        }
        if (matches.size() > 1) {
            log.warn("Ambiguous phone lookup matched {} accounts; refusing phone-based lookup", matches.size());
        }
        return Optional.empty();
    }

    private void recordFailedResetAttempt(Long accountId, String resetTokenKey) {
        String attemptsKey = PASSWORD_RESET_ATTEMPTS_KEY_PREFIX + accountId;
        Long attempts = redisTemplate.opsForValue().increment(attemptsKey);
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(attemptsKey, Duration.ofMinutes(passwordResetTokenExpirationMinutes));
        }
        if (attempts != null && attempts >= PASSWORD_RESET_MAX_FAILED_ATTEMPTS) {
            redisTemplate.delete(resetTokenKey);
            redisTemplate.delete(attemptsKey);
            throw new AppException(ErrorCode.PASSWORD_RESET_RATE_LIMIT_EXCEEDED,
                    "Bạn đã nhập sai mã xác thực quá nhiều lần. Vui lòng yêu cầu mã mới");
        }
    }

    private RecoveryTarget resolveRecoveryTarget(String phoneNumber, String email) {
        String trimmedPhone = phoneNumber != null ? phoneNumber.trim() : null;
        if (trimmedPhone != null && !trimmedPhone.isEmpty()) {
            return new RecoveryTarget(trimmedPhone, true);
        }
        String normalizedEmail = AuthValidation.normalizeOptionalEmail(email);
        if (normalizedEmail != null) {
            if (!AuthValidation.isValidEmailFormat(normalizedEmail)) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Định dạng email không hợp lệ");
            }
            return new RecoveryTarget(normalizedEmail, false);
        }
        throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
    }

    private boolean shouldExposeDevOtp() {
        if (!authOtpProperties.otpExposeDevCode() || environment == null) {
            return false;
        }
        Set<String> profiles = Arrays.stream(environment.getActiveProfiles())
                .map(profile -> profile.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return !profiles.contains("prod")
                && !profiles.contains("production")
                && (profiles.contains("dev") || profiles.contains("local"));
    }

    private record RecoveryTarget(String identifier, boolean byPhone) {
    }

    private void enforcePasswordResetRateLimit(String identifier) {
        String key = PASSWORD_RESET_RATE_LIMIT_KEY_PREFIX + sha256(identifier);
        redisTemplate.opsForValue().setIfAbsent(key, "0", PASSWORD_RESET_RATE_LIMIT_WINDOW);
        Long requestCount = redisTemplate.opsForValue().increment(key);
        if (requestCount == null) {
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
        Long remainingTtl = redisTemplate.getExpire(key);
        if (requestCount == 1 || (remainingTtl != null && remainingTtl < 0)) {
            Boolean expirySet = redisTemplate.expire(key, PASSWORD_RESET_RATE_LIMIT_WINDOW);
            if (!Boolean.TRUE.equals(expirySet)) {
                redisTemplate.delete(key);
                throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
            }
        }
        if (requestCount > PASSWORD_RESET_MAX_REQUESTS) {
            throw new AppException(ErrorCode.PASSWORD_RESET_RATE_LIMIT_EXCEEDED);
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    /**
     * AUTH_CHANGE_PASSWORD - Verifies the current password and updates the authenticated account's password.
     */
    @Override
    @Transactional
    public void changePassword(String authorizationHeader, ChangePasswordRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND));

        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new AppException(ErrorCode.PASSWORD_INCORRECT);
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mật khẩu mới và mật khẩu xác nhận không khớp");
        }

        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userAccountRepository.save(account);
        jwtTokenProvider.invalidateToken(authorizationHeader);
        jwtTokenProvider.invalidateUserTokens(userId);
    }
}
