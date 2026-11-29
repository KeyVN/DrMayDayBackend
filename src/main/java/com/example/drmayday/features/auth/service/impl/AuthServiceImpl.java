package com.example.drmayday.features.auth.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.auth.config.AuthenticationProperties;
import com.example.drmayday.features.auth.dto.ChangePasswordRequest;
import com.example.drmayday.features.auth.dto.ForgotPasswordRequest;
import com.example.drmayday.features.auth.dto.LoginRequest;
import com.example.drmayday.features.auth.dto.LoginResponse;
import com.example.drmayday.features.auth.dto.ResetPasswordRequest;
import com.example.drmayday.features.auth.service.AuthService;
import com.example.drmayday.features.auth.service.PasswordResetSmsSender;
import com.example.drmayday.features.security.JwtTokenProvider;
import com.example.drmayday.repository.UserAccountRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class AuthServiceImpl implements AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String PASSWORD_RESET_TOKEN_KEY_PREFIX = "password-reset:token:";
    private static final String PASSWORD_RESET_RATE_LIMIT_KEY_PREFIX = "password-reset:rate:";
    private static final int PASSWORD_RESET_MAX_REQUESTS = 5;
    private static final Duration PASSWORD_RESET_RATE_LIMIT_WINDOW = Duration.ofMinutes(15);
    private static final Pattern PHONE_NUMBER_PATTERN = Pattern.compile("^0[0-9]{9}$");

    private final UserAccountRepository userAccountRepository;
    private final StringRedisTemplate redisTemplate;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordResetSmsSender passwordResetSmsSender;
    private final long passwordResetTokenExpirationMinutes;

    public AuthServiceImpl(UserAccountRepository userAccountRepository,
                           StringRedisTemplate redisTemplate,
                           PasswordEncoder passwordEncoder,
                           JwtTokenProvider jwtTokenProvider,
                           PasswordResetSmsSender passwordResetSmsSender,
                           AuthenticationProperties authenticationProperties) {
        this.userAccountRepository = userAccountRepository;
        this.redisTemplate = redisTemplate;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordResetSmsSender = passwordResetSmsSender;
        this.passwordResetTokenExpirationMinutes = authenticationProperties.passwordResetTokenExpirationMinutes();
    }

    /**
     * AUTH_LOGIN - Accepts a username or phone number and password, verifies an active account, and issues a JWT access token.
     */
    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String loginIdentifier = request.loginIdentifier().trim();
        Optional<UserAccount> accountResult = userAccountRepository.findByUsername(loginIdentifier);
        if (accountResult.isEmpty() && PHONE_NUMBER_PATTERN.matcher(loginIdentifier).matches()) {
            accountResult = userAccountRepository.findByPerson_PhoneNumber(loginIdentifier);
        }
        UserAccount account = accountResult
                .orElseThrow(() -> new AppException(ErrorCode.PASSWORD_INCORRECT));

        if (!Boolean.TRUE.equals(account.getActive())
                || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new AppException(ErrorCode.PASSWORD_INCORRECT);
        }

        String phoneNumber = account.getPerson().getPhoneNumber();
        String roleName = account.getRole().getName();
        String token = jwtTokenProvider.generateToken(
                account.getAccountId(),
                account.getPerson().getPersonId(),
                account.getUsername(),
                phoneNumber,
                roleName
        );
        LoginResponse.UserInfo userInfo = new LoginResponse.UserInfo(
                account.getAccountId(),
                account.getPerson().getPersonId(),
                account.getUsername(),
                account.getPerson().getFullName(),
                phoneNumber,
                account.getRole().getRoleId(),
                roleName,
                account.getActive()
        );
        return new LoginResponse(
                token,
                "Bearer",
                jwtTokenProvider.getAccessTokenExpirationSeconds(),
                userInfo
        );
    }

    /**
     * AUTH_LOGOUT - Invalidates the supplied bearer token.
     */
    @Override
    @Transactional
    public void logout(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new AppException(ErrorCode.USER_NOT_AUTHENTICATED);
        }
        jwtTokenProvider.invalidateToken(authorizationHeader);
    }

    /**
     * AUTH_FORGOT_PASSWORD - Starts recovery for a 10-digit phone number, sends a code without revealing account existence, and limits requests to five per 15 minutes.
     */
    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String phoneNumber = request.phoneNumber().trim();
        enforcePasswordResetRateLimit(phoneNumber);
        Optional<UserAccount> accountResult = userAccountRepository.findByPerson_PhoneNumber(phoneNumber);
        if (accountResult.isEmpty() || !Boolean.TRUE.equals(accountResult.get().getActive())) {
            return;
        }
        UserAccount account = accountResult.get();

        String code = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        redisTemplate.opsForValue().set(
                PASSWORD_RESET_TOKEN_KEY_PREFIX + account.getAccountId(),
                passwordEncoder.encode(code),
                Duration.ofMinutes(passwordResetTokenExpirationMinutes)
        );

        passwordResetSmsSender.send(phoneNumber, code, passwordResetTokenExpirationMinutes);
    }

    /**
     * AUTH_RESET_PASSWORD - Validates a one-time reset token and updates the password for the associated account.
     */
    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String phoneNumber = request.phoneNumber().trim();
        UserAccount account = userAccountRepository.findByPerson_PhoneNumber(phoneNumber)
                .orElseThrow(() -> new AppException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID));

        String resetTokenKey = PASSWORD_RESET_TOKEN_KEY_PREFIX + account.getAccountId();
        String encodedResetToken = redisTemplate.opsForValue().get(resetTokenKey);
        if (encodedResetToken == null || !passwordEncoder.matches(request.resetToken(), encodedResetToken)) {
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
        jwtTokenProvider.invalidateUserTokens(account.getAccountId());
    }

    private void enforcePasswordResetRateLimit(String phoneNumber) {
        String key = PASSWORD_RESET_RATE_LIMIT_KEY_PREFIX + sha256(phoneNumber);
        Long requestCount = redisTemplate.opsForValue().increment(key);
        if (requestCount == null) {
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
        if (requestCount == 1) {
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
