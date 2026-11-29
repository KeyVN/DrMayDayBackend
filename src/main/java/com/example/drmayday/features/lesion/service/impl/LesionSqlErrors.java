package com.example.drmayday.features.lesion.service.impl;

import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

/**
 * Identifies database errors by SQLState, not by constraint name or message text.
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

    private static String sqlState(DataIntegrityViolationException ex) {
        return ex.getMostSpecificCause() instanceof SQLException sqlException
                ? sqlException.getSQLState()
                : null;
    }
}
