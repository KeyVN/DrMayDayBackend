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
            "ALTER TABLE public.chitietketquanghiemphap ADD COLUMN IF NOT EXISTS la_can_nguyen_khac BOOLEAN NOT NULL DEFAULT FALSE;",
            "ALTER TABLE public.benhnhan ADD COLUMN IF NOT EXISTS noi_lam_viec VARCHAR(255);",
            "UPDATE public.loainghiemphap SET la_can_nguyen_khac = TRUE WHERE ten_nghiem_phap = 'Căn nguyên khác' AND la_can_nguyen_khac = FALSE;",
            """
            DO $$
            BEGIN
                IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_nghiemphap_phanloai') THEN
                    ALTER TABLE public.loainghiemphap ADD CONSTRAINT uq_nghiemphap_phanloai UNIQUE (ma_nghiem_phap, la_can_nguyen_khac);
                END IF;
            END $$;""",
            """
            DO $$
            BEGIN
                IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_kqnp_phanloai') THEN
                    ALTER TABLE public.chitietketquanghiemphap ADD CONSTRAINT fk_kqnp_phanloai FOREIGN KEY (loai_nghiem_phap, la_can_nguyen_khac) REFERENCES public.loainghiemphap (ma_nghiem_phap, la_can_nguyen_khac) ON DELETE RESTRICT;
                END IF;
            END $$;""",
            """
            DO $$
            BEGIN
                IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_kqnp_can_nguyen_detail') THEN
                    ALTER TABLE public.chitietketquanghiemphap ADD CONSTRAINT ck_kqnp_can_nguyen_detail CHECK (((la_can_nguyen_khac IS TRUE) AND can_nguyen_khac_ten IS NOT NULL AND btrim(can_nguyen_khac_ten) <> '') OR (NOT (la_can_nguyen_khac IS TRUE) AND can_nguyen_khac_ten IS NULL));
                END IF;
            END $$;""",
            "CREATE INDEX IF NOT EXISTS idx_nguoi_so_dien_thoai ON public.nguoi (so_dien_thoai);",
            "CREATE INDEX IF NOT EXISTS idx_notifications_account_reference ON public.notifications (ma_tai_khoan, reference_id) WHERE reference_id IS NOT NULL;",
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_notifications_uas7_daily ON public.notifications (ma_tai_khoan, reference_id) WHERE reference_id LIKE 'uas7:%';",
            "CREATE INDEX IF NOT EXISTS idx_device_tokens_fcm ON public.device_tokens (fcm_token);",
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_khoa_branch_name_ci ON public.khoa (ma_chi_nhanh, LOWER(BTRIM(ten_khoa)));"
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
