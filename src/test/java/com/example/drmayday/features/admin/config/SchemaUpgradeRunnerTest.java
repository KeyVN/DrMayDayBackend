package com.example.drmayday.features.admin.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("SchemaUpgradeRunner")
class SchemaUpgradeRunnerTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Executes all 9 idempotent DDL statements in dependency order")
    void upgradeSchema_executesAllIdempotentStatementsInOrder() {
        SchemaUpgradeRunner runner = new SchemaUpgradeRunner(jdbcTemplate);

        int appliedCount = runner.upgradeSchema();

        assertThat(appliedCount).isEqualTo(9);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, times(9)).execute(sqlCaptor.capture());

        List<String> executedSql = sqlCaptor.getAllValues();
        assertThat(executedSql).hasSize(9);
        assertThat(executedSql).allSatisfy(sql -> assertThat(sql).containsIgnoringCase("IF NOT EXISTS"));

        assertThat(executedSql.get(0))
                .contains("ALTER TABLE public.nguoi")
                .contains("email VARCHAR(255)");
        assertThat(executedSql.get(1))
                .contains("CREATE UNIQUE INDEX IF NOT EXISTS uq_nguoi_email_lower")
                .contains("ON public.nguoi (LOWER(email))")
                .contains("WHERE email IS NOT NULL");
        assertThat(executedSql.get(2))
                .contains("CREATE TABLE IF NOT EXISTS public.user_notification_settings")
                .contains("REFERENCES public.taikhoan(ma_tai_khoan) ON DELETE CASCADE")
                .contains("nhac_lich_hen")
                .contains("ket_qua_xet_nghiem")
                .contains("nhac_cham_uas7")
                .contains("am_thanh_thong_bao");
        assertThat(executedSql.get(3))
                .contains("CREATE TABLE IF NOT EXISTS public.khoa")
                .contains("REFERENCES public.chinhanh(ma_chi_nhanh) ON DELETE CASCADE")
                .contains("ten_khoa VARCHAR(150) NOT NULL");
        assertThat(executedSql.get(4))
                .contains("CREATE INDEX IF NOT EXISTS idx_khoa_chi_nhanh ON public.khoa (ma_chi_nhanh)");
        assertThat(executedSql.get(5))
                .contains("ALTER TABLE public.phongkham")
                .contains("ma_khoa BIGINT REFERENCES public.khoa(ma_khoa) ON DELETE SET NULL");
        assertThat(executedSql.get(6))
                .contains("CREATE INDEX IF NOT EXISTS idx_phongkham_khoa ON public.phongkham (ma_khoa)");
        assertThat(executedSql.get(7))
                .contains("ALTER TABLE public.loainghiemphap")
                .contains("la_can_nguyen_khac BOOLEAN NOT NULL DEFAULT FALSE");
        assertThat(executedSql.get(8))
                .contains("ALTER TABLE public.chitietketquanghiemphap")
                .contains("la_can_nguyen_khac BOOLEAN NOT NULL DEFAULT FALSE");
    }

    @Test
    @DisplayName("Running ApplicationRunner multiple times stays idempotent without errors")
    void run_repeatedExecution_isIdempotent() {
        SchemaUpgradeRunner runner = new SchemaUpgradeRunner(jdbcTemplate);

        assertThatCode(() -> {
            runner.run(new DefaultApplicationArguments());
            runner.run(new DefaultApplicationArguments());
        }).doesNotThrowAnyException();

        verify(jdbcTemplate, times(18)).execute(anyString());
    }

    @Test
    @DisplayName("Logs warning and continues remaining statements when one DDL statement fails")
    void upgradeSchema_jdbcErrorOnSingleStatement_doesNotBlockStartupOrRemainingStatements() {
        doThrow(new DataAccessResourceFailureException("Transient DDL error"))
                .doNothing()
                .when(jdbcTemplate)
                .execute(anyString());

        SchemaUpgradeRunner runner = new SchemaUpgradeRunner(jdbcTemplate);

        int appliedCount = runner.upgradeSchema();

        assertThat(appliedCount).isEqualTo(8);
        verify(jdbcTemplate, times(9)).execute(anyString());
    }

    @Test
    @DisplayName("Uses highest precedence order and ConditionalOnProperty enabled by default")
    void metadataAndConditionalRegistration_matchesContract() {
        Order order = SchemaUpgradeRunner.class.getAnnotation(Order.class);
        assertThat(order).isNotNull();
        assertThat(order.value()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);

        ConditionalOnProperty conditional = SchemaUpgradeRunner.class.getAnnotation(ConditionalOnProperty.class);
        assertThat(conditional).isNotNull();
        assertThat(conditional.name()).containsExactly("app.schema-upgrade.enabled");
        assertThat(conditional.havingValue()).isEqualTo("true");
        assertThat(conditional.matchIfMissing()).isTrue();

        ApplicationContextRunner contextRunner = new ApplicationContextRunner()
                .withBean(JdbcTemplate.class, () -> mock(JdbcTemplate.class))
                .withUserConfiguration(SchemaUpgradeRunner.class);

        contextRunner.run(ctx -> assertThat(ctx).hasSingleBean(SchemaUpgradeRunner.class));
        contextRunner.withPropertyValues("app.schema-upgrade.enabled=true")
                .run(ctx -> assertThat(ctx).hasSingleBean(SchemaUpgradeRunner.class));
        contextRunner.withPropertyValues("app.schema-upgrade.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(SchemaUpgradeRunner.class));
    }
}
