-- =============================================================================
-- Migration: 2026-12-10 - Idempotent gap-remediation schema foundation
-- Safe & idempotent: uses IF NOT EXISTS so existing Railway DBs upgrade in place.
-- =============================================================================

SET client_encoding = 'UTF8';

BEGIN;

SET LOCAL search_path = public;

ALTER TABLE public.nguoi
    ADD COLUMN IF NOT EXISTS email VARCHAR(255);

CREATE UNIQUE INDEX IF NOT EXISTS uq_nguoi_email_lower
    ON public.nguoi (LOWER(email))
    WHERE email IS NOT NULL;

CREATE TABLE IF NOT EXISTS public.user_notification_settings (
    ma_tai_khoan       BIGINT PRIMARY KEY REFERENCES public.taikhoan(ma_tai_khoan) ON DELETE CASCADE,
    nhac_lich_hen      BOOLEAN NOT NULL DEFAULT TRUE,
    ket_qua_xet_nghiem BOOLEAN NOT NULL DEFAULT TRUE,
    nhac_cham_uas7     BOOLEAN NOT NULL DEFAULT TRUE,
    am_thanh_thong_bao BOOLEAN NOT NULL DEFAULT TRUE,
    thoi_diem_cap_nhat TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.khoa (
    ma_khoa            BIGSERIAL PRIMARY KEY,
    ma_chi_nhanh       BIGINT NOT NULL REFERENCES public.chinhanh(ma_chi_nhanh) ON DELETE CASCADE,
    ten_khoa           VARCHAR(150) NOT NULL,
    mo_ta              TEXT,
    dang_hoat_dong     BOOLEAN NOT NULL DEFAULT TRUE,
    thoi_diem_tao      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    thoi_diem_cap_nhat TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_khoa_chi_nhanh
    ON public.khoa (ma_chi_nhanh);

ALTER TABLE public.phongkham
    ADD COLUMN IF NOT EXISTS ma_khoa BIGINT REFERENCES public.khoa(ma_khoa) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_phongkham_khoa
    ON public.phongkham (ma_khoa);

COMMIT;
