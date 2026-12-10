package com.example.drmayday.features.admin.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Applies idempotent PostgreSQL DDL upgrades on startup so existing Railway databases
 * receive schema additions safely without data loss.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "app.schema-upgrade.enabled", havingValue = "true", matchIfMissing = true)
public class SchemaUpgradeRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaUpgradeRunner.class);

    static final List<String> UPGRADE_STATEMENTS = List.of(
            "ALTER TABLE public.nguoi ADD COLUMN IF NOT EXISTS email VARCHAR(255);",
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_nguoi_email_lower ON public.nguoi (LOWER(email)) WHERE email IS NOT NULL;",
            """
            CREATE TABLE IF NOT EXISTS public.user_notification_settings (
                ma_tai_khoan BIGINT PRIMARY KEY REFERENCES public.taikhoan(ma_tai_khoan) ON DELETE CASCADE,
                nhac_lich_hen BOOLEAN NOT NULL DEFAULT TRUE,
                ket_qua_xet_nghiem BOOLEAN NOT NULL DEFAULT TRUE,
                nhac_cham_uas7 BOOLEAN NOT NULL DEFAULT TRUE,
                am_thanh_thong_bao BOOLEAN NOT NULL DEFAULT TRUE,
                thoi_diem_cap_nhat TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );""",
            """
            CREATE TABLE IF NOT EXISTS public.khoa (
                ma_khoa BIGSERIAL PRIMARY KEY,
                ma_chi_nhanh BIGINT NOT NULL REFERENCES public.chinhanh(ma_chi_nhanh) ON DELETE CASCADE,
                ten_khoa VARCHAR(150) NOT NULL,
                mo_ta TEXT,
                dang_hoat_dong BOOLEAN NOT NULL DEFAULT TRUE,
                thoi_diem_tao TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                thoi_diem_cap_nhat TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );""",
            "CREATE INDEX IF NOT EXISTS idx_khoa_chi_nhanh ON public.khoa (ma_chi_nhanh);",
            "ALTER TABLE public.phongkham ADD COLUMN IF NOT EXISTS ma_khoa BIGINT REFERENCES public.khoa(ma_khoa) ON DELETE SET NULL;",
            "CREATE INDEX IF NOT EXISTS idx_phongkham_khoa ON public.phongkham (ma_khoa);",
            "ALTER TABLE public.loainghiemphap ADD COLUMN IF NOT EXISTS la_can_nguyen_khac BOOLEAN NOT NULL DEFAULT FALSE;",
            "ALTER TABLE public.chitietketquanghiemphap ADD COLUMN IF NOT EXISTS la_can_nguyen_khac BOOLEAN NOT NULL DEFAULT FALSE;"
    );

    private final JdbcTemplate jdbcTemplate;

    public SchemaUpgradeRunner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        upgradeSchema();
    }

    /**
     * Executes each idempotent DDL statement in dependency order.
     *
     * @return number of DDL statements executed without error
     */
    public int upgradeSchema() {
        int appliedCount = 0;
        for (String statement : UPGRADE_STATEMENTS) {
            try {
                jdbcTemplate.execute(statement);
                appliedCount++;
            } catch (Exception ex) {
                log.warn("Skipped schema upgrade statement due to error: {}", ex.getMessage());
            }
        }
        log.info("Idempotent schema upgrade completed ({}/{} statements applied).",
                appliedCount, UPGRADE_STATEMENTS.size());
        return appliedCount;
    }
}
