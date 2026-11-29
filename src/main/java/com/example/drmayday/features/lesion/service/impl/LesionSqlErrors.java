package com.example.drmayday.features.lesion.service.impl;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

/**
 * Identifies database errors by SQLState. The constraint name is only for writes with several
 * foreign keys, where the SQLState alone cannot say which parent is gone.
 */
final class LesionSqlErrors {

    private static final String FOREIGN_KEY_VIOLATION = "23503";
    private static final String CHECK_VIOLATION = "23514";

    private LesionSqlErrors() {
    }

    static boolean isForeignKeyViolation(DataIntegrityViolationException ex) {
        return FOREIGN_KEY_VIOLATION.equals(sqlState(ex));
    }

    static boolean isCheckViolation(DataIntegrityViolationException ex) {
        return CHECK_VIOLATION.equals(sqlState(ex));
    }

    /** Returns null when Hibernate could not extract a name. */
    static String constraintName(DataIntegrityViolationException ex) {
        for (Throwable cause = ex.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return violation.getConstraintName();
            }
        }
        return null;
    }

    private static String sqlState(DataIntegrityViolationException ex) {
        return ex.getMostSpecificCause() instanceof SQLException sqlException
                ? sqlException.getSQLState()
                : null;
    }
}
