package com.example.drmayday.common.exception;
import com.example.drmayday.common.dto.BaseResponse;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Locale;

/**
 * Centralized exception handler that standardizes error responses across the system.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AppException.class)
    public ResponseEntity<BaseResponse<Void>> handleAppException(AppException ex) {
        ErrorCode errorCode = ex.getErrorCode();
        log.warn("AppException [code={}, message={}]", errorCode.getCode(), ex.getMessage());
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(BaseResponse.error(errorCode.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse<Void>> handleValidationException(MethodArgumentNotValidException ex) {
        log.warn("Input validation failed: {}", ex.getMessage());
        FieldError fieldError = ex.getBindingResult().getFieldError();

        if (fieldError != null) {
            return buildValidationErrorResponse(fieldError.getDefaultMessage(), fieldError.getCode());
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.MISSING_REQUIRED_PARAMETER.getCode(),
                        ErrorCode.MISSING_REQUIRED_PARAMETER.getMessage()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<BaseResponse<Void>> handleConstraintViolationException(ConstraintViolationException ex) {
        log.warn("Constraint validation failed: {}", ex.getMessage());
        ConstraintViolation<?> violation = ex.getConstraintViolations().stream().findFirst().orElse(null);
        if (violation != null) {
            String constraintCode = violation.getConstraintDescriptor() != null
                    && violation.getConstraintDescriptor().getAnnotation() != null
                    ? violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName()
                    : null;
            return buildValidationErrorResponse(violation.getMessage(), constraintCode);
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.INVALID_PARAMETER_VALUE.getCode(),
                        ErrorCode.INVALID_PARAMETER_VALUE.getMessage()));
    }

    private ResponseEntity<BaseResponse<Void>> buildValidationErrorResponse(String defaultMessage, String constraintCode) {
        if ("2004".equals(defaultMessage)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(BaseResponse.error(ErrorCode.INVALID_PHONE_NUMBER_FORMAT.getCode(),
                            ErrorCode.INVALID_PHONE_NUMBER_FORMAT.getMessage()));
        }
        if ("2003".equals(defaultMessage)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(BaseResponse.error(ErrorCode.INVALID_PARAMETER_VALUE.getCode(),
                            ErrorCode.INVALID_PARAMETER_VALUE.getMessage()));
        }
        if ("2001".equals(defaultMessage)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(BaseResponse.error(ErrorCode.MISSING_REQUIRED_PARAMETER.getCode(),
                            ErrorCode.MISSING_REQUIRED_PARAMETER.getMessage()));
        }

        boolean isRequiredConstraint = "NotBlank".equals(constraintCode)
                || "NotNull".equals(constraintCode)
                || "NotEmpty".equals(constraintCode);
        ErrorCode targetCode = isRequiredConstraint
                ? ErrorCode.MISSING_REQUIRED_PARAMETER
                : ErrorCode.INVALID_PARAMETER_VALUE;
        String resolvedMessage = resolveValidationMessage(defaultMessage, targetCode.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(targetCode.getCode(), resolvedMessage));
    }

    private String resolveValidationMessage(String rawMessage, String defaultMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return defaultMessage;
        }
        String normalized = rawMessage.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("must ") || normalized.startsWith("size must ")) {
            return defaultMessage;
        }
        return rawMessage.trim();
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<BaseResponse<Void>> handleTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        log.warn("Input parameter type mismatch: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.INVALID_PARAMETER_TYPE.getCode(),
                        ErrorCode.INVALID_PARAMETER_TYPE.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<BaseResponse<Void>> handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("Access denied due to insufficient permissions: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(BaseResponse.error(ErrorCode.SLIDE_FORBIDDEN.getCode(),
                        ErrorCode.SLIDE_FORBIDDEN.getMessage()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<BaseResponse<Void>> handleAuthenticationException(AuthenticationException ex) {
        log.warn("Authentication failed: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(BaseResponse.error(ErrorCode.TOKEN_INVALID.getCode(),
                        ErrorCode.TOKEN_INVALID.getMessage()));
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<BaseResponse<Void>> handleHttpMessageNotReadableException(org.springframework.http.converter.HttpMessageNotReadableException ex) {
        log.warn("Failed to read request body: {}", ex.getMessage());
        tools.jackson.core.JacksonException jackson = findCause(ex, tools.jackson.core.JacksonException.class);
        if (jackson instanceof tools.jackson.databind.exc.UnrecognizedPropertyException) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(BaseResponse.error(ErrorCode.INVALID_PARAMETER_VALUE.getCode(), describeUnreadableBody(ex)));
        }
        if (jackson instanceof tools.jackson.databind.exc.MismatchedInputException) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(BaseResponse.error(ErrorCode.INVALID_PARAMETER_TYPE.getCode(),
                            describeUnreadableBody(ex)));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.INVALID_PARAMETER_VALUE.getCode(), describeUnreadableBody(ex)));
    }

    /**
     * Builds a specific message for an unreadable body: names the offending field when Jackson
     * reports one (e.g. "items[0].so_luong"), otherwise says whether the JSON is malformed or missing.
     */
    static String describeUnreadableBody(org.springframework.http.converter.HttpMessageNotReadableException ex) {
        tools.jackson.core.JacksonException jackson = findCause(ex, tools.jackson.core.JacksonException.class);
        if (jackson == null) {
            return "Thiếu hoặc không đọc được nội dung request body";
        }
        if (jackson instanceof tools.jackson.core.exc.StreamReadException) {
            return "Nội dung request body không phải JSON hợp lệ";
        }
        String field = toFieldPath(jackson.getPath());
        if (field.isEmpty()) {
            return ErrorCode.INVALID_PARAMETER_VALUE.getMessage();
        }
        if (jackson instanceof tools.jackson.databind.exc.UnrecognizedPropertyException) {
            return "Trường không được hỗ trợ: " + field;
        }
        return "Giá trị của trường " + field + " không đúng kiểu dữ liệu";
    }

    private static <T extends Throwable> T findCause(Throwable ex, Class<T> type) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return null;
    }

    /** Joins Jackson's reference path into "a.b[0].c", using the JSON property names. */
    private static String toFieldPath(java.util.List<tools.jackson.core.JacksonException.Reference> path) {
        StringBuilder sb = new StringBuilder();
        for (tools.jackson.core.JacksonException.Reference ref : path) {
            if (ref.getPropertyName() != null) {
                if (!sb.isEmpty()) {
                    sb.append('.');
                }
                sb.append(ref.getPropertyName());
            } else if (ref.getIndex() >= 0) {
                sb.append('[').append(ref.getIndex()).append(']');
            }
        }
        return sb.toString();
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<BaseResponse<Void>> handleDataIntegrityViolationException(org.springframework.dao.DataIntegrityViolationException ex) {
        log.warn("Database integrity constraint violation: {}", ex.getMessage(), ex);
        String constraintName = extractConstraintName(ex);
        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase(Locale.ROOT) : "";
        boolean isUniqueViolation = (constraintName != null && constraintName.startsWith("uq_"))
                || msg.contains("duplicate key")
                || msg.contains("unique constraint")
                || msg.contains("violates unique")
                || msg.contains("uq_")
                || (msg.contains("unique") && msg.contains("constraint"));
        if (isUniqueViolation) {
            return mapUniqueConstraintViolation(constraintName, msg);
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.INVALID_PARAMETER_VALUE.getCode(),
                        ErrorCode.INVALID_PARAMETER_VALUE.getMessage()));
    }

    private ResponseEntity<BaseResponse<Void>> mapUniqueConstraintViolation(String constraintName, String lowerMsg) {
        String key = constraintName != null ? constraintName.toLowerCase(Locale.ROOT) : lowerMsg;
        if (key.contains("uq_tai_khoan_nguoi")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.PERSON_ALREADY_HAS_USER_ACCOUNT.getCode(),
                            ErrorCode.PERSON_ALREADY_HAS_USER_ACCOUNT.getMessage()));
        }
        if (key.contains("uq_benh_nhan_ma_his")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS.getCode(),
                            ErrorCode.PATIENT_HIS_CODE_ALREADY_EXISTS.getMessage()));
        }
        if (key.contains("uq_vai_tro_ten")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.ROLE_ALREADY_EXISTS.getCode(),
                            ErrorCode.ROLE_ALREADY_EXISTS.getMessage()));
        }
        if (key.contains("uq_quyen_han_ten")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.PERMISSION_ALREADY_EXISTS.getCode(),
                            ErrorCode.PERMISSION_ALREADY_EXISTS.getMessage()));
        }
        if (key.contains("uq_phienkham_lan_kham")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.DUPLICATE_EXAM_SEQUENCE.getCode(),
                            ErrorCode.DUPLICATE_EXAM_SEQUENCE.getMessage()));
        }
        if (key.contains("uq_nhatkyuas_benhnhan_ngay")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.UAS7_RECORD_ALREADY_EXISTS_TODAY.getCode(),
                            ErrorCode.UAS7_RECORD_ALREADY_EXISTS_TODAY.getMessage()));
        }
        if (key.contains("uq_nguoi_email_lower")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.SLIDE_CONFLICT.getCode(), "Email đã được sử dụng"));
        }
        if (key.contains("so_dien_thoai") || key.contains("phone")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResponse.error(ErrorCode.USER_PHONE_ALREADY_EXISTS.getCode(),
                            ErrorCode.USER_PHONE_ALREADY_EXISTS.getMessage()));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(BaseResponse.error(ErrorCode.SLIDE_CONFLICT.getCode(),
                        "Dữ liệu bị trùng lặp hoặc xung đột"));
    }

    private String extractConstraintName(Throwable ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            if (cursor instanceof org.hibernate.exception.ConstraintViolationException cve
                    && cve.getConstraintName() != null) {
                return cve.getConstraintName();
            }
            cursor = cursor.getCause();
        }
        return null;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<BaseResponse<Void>> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex) {
        log.warn("Max upload size exceeded: {}", ex.getMessage());
        return ResponseEntity.status(ErrorCode.FILE_SIZE_EXCEEDS_LIMIT.getHttpStatus())
                .body(BaseResponse.error(ErrorCode.FILE_SIZE_EXCEEDS_LIMIT.getCode(),
                        ErrorCode.FILE_SIZE_EXCEEDS_LIMIT.getMessage()));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<BaseResponse<Void>> handleMissingServletRequestPartException(MissingServletRequestPartException ex) {
        log.warn("Missing request part: {}", ex.getMessage());
        if ("file".equalsIgnoreCase(ex.getRequestPartName())) {
            return ResponseEntity.status(ErrorCode.IMAGE_FILE_REQUIRED.getHttpStatus())
                    .body(BaseResponse.error(ErrorCode.IMAGE_FILE_REQUIRED.getCode(),
                            ErrorCode.IMAGE_FILE_REQUIRED.getMessage()));
        }
        return ResponseEntity.status(ErrorCode.MISSING_REQUIRED_PARAMETER.getHttpStatus())
                .body(BaseResponse.error(ErrorCode.MISSING_REQUIRED_PARAMETER.getCode(),
                        ErrorCode.MISSING_REQUIRED_PARAMETER.getMessage()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<BaseResponse<Void>> handleMissingServletRequestParameterException(MissingServletRequestParameterException ex) {
        log.warn("Missing request parameter: {}", ex.getMessage());
        if ("file".equalsIgnoreCase(ex.getParameterName())) {
            return ResponseEntity.status(ErrorCode.IMAGE_FILE_REQUIRED.getHttpStatus())
                    .body(BaseResponse.error(ErrorCode.IMAGE_FILE_REQUIRED.getCode(),
                            ErrorCode.IMAGE_FILE_REQUIRED.getMessage()));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.MISSING_REQUIRED_PARAMETER.getCode(),
                        ErrorCode.MISSING_REQUIRED_PARAMETER.getMessage()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<BaseResponse<Void>> handleNoResourceFoundException(NoResourceFoundException ex) {
        log.warn("Endpoint or static resource not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(BaseResponse.error(ErrorCode.RESOURCE_NOT_FOUND.getCode(),
                        ErrorCode.RESOURCE_NOT_FOUND.getMessage()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<BaseResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        log.warn("HTTP method not supported: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(BaseResponse.error("405", "Phương thức HTTP không được hỗ trợ"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<BaseResponse<Void>> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        log.warn("Unsupported media type: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(BaseResponse.error("415", "Định dạng dữ liệu không được hỗ trợ"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Void>> handleGeneralException(Exception ex) {
        log.error("Unhandled system exception: ", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(BaseResponse.error(ErrorCode.INTERNAL_SERVER_ERROR.getCode(),
                        ErrorCode.INTERNAL_SERVER_ERROR.getMessage()));
    }
}
