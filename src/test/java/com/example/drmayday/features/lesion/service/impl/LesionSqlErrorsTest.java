package com.example.drmayday.features.lesion.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// covers: AC-3, AC-6, AC-8
class LesionSqlErrorsTest {

    // Production wraps the driver exception: Spring, then Hibernate, then the SQLException
    private static DataIntegrityViolationException wrapped(String sqlState) {
        return new DataIntegrityViolationException("x",
                new RuntimeException("x", new SQLException("x", sqlState)));
    }

    @Nested
    @DisplayName("isForeignKeyViolation")
    class ForeignKey {

        @Test
        @DisplayName("[Happy Path] Đọc được SQLState 23503 nằm sâu trong chuỗi nguyên nhân")
        void detectsNestedForeignKeyViolation() {
            assertTrue(LesionSqlErrors.isForeignKeyViolation(wrapped("23503")));
        }

        @Test
        @DisplayName("[Unhappy Path] SQLState khác hoặc không có SQLException trả false")
        void rejectsOtherCauses() {
            assertFalse(LesionSqlErrors.isForeignKeyViolation(wrapped("23514")));
            assertFalse(LesionSqlErrors.isForeignKeyViolation(new DataIntegrityViolationException("x")));
        }
    }

    @Nested
    @DisplayName("isCheckViolation")
    class Check {

        @Test
        @DisplayName("[Happy Path] Đọc được SQLState 23514 nằm sâu trong chuỗi nguyên nhân")
        void detectsNestedCheckViolation() {
            assertTrue(LesionSqlErrors.isCheckViolation(wrapped("23514")));
        }

        @Test
        @DisplayName("[Unhappy Path] SQLState khác hoặc không có SQLException trả false")
        void rejectsOtherCauses() {
            assertFalse(LesionSqlErrors.isCheckViolation(wrapped("23503")));
            assertFalse(LesionSqlErrors.isCheckViolation(
                    new DataIntegrityViolationException("x", new IllegalStateException())));
        }
    }
}
