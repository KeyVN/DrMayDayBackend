package com.example.drmayday.features.admin.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SeedUtf8RepairRunner")
class SeedUtf8RepairRunnerTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Performs zero writes when seed tables already contain clean UTF-8 text")
    void repairIfCorrupted_cleanDatabase_isNoOp() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(0);
        SeedUtf8RepairRunner runner = new SeedUtf8RepairRunner(jdbcTemplate);

        int updated = runner.repairIfCorrupted();

        assertThat(updated).isZero();
        verify(jdbcTemplate, never()).update(anyString());
    }

    @Test
    @DisplayName("Repairs all canonical seed tables when corrupted '??' labels are detected")
    void repairIfCorrupted_corruptedDatabase_executesAllRepairStatements() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(14);
        when(jdbcTemplate.update(anyString())).thenReturn(2);
        SeedUtf8RepairRunner runner = new SeedUtf8RepairRunner(jdbcTemplate);

        int updated = runner.repairIfCorrupted();

        assertThat(updated).isEqualTo(16);
        verify(jdbcTemplate, times(8)).update(anyString());
    }

    @Test
    @DisplayName("Catches JDBC errors gracefully so application startup is never blocked")
    void repairIfCorrupted_jdbcError_doesNotThrow() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class)))
                .thenThrow(new RuntimeException("Table not initialized"));
        SeedUtf8RepairRunner runner = new SeedUtf8RepairRunner(jdbcTemplate);

        int updated = runner.repairIfCorrupted();

        assertThat(updated).isZero();
        verify(jdbcTemplate, never()).update(anyString());
    }
}
