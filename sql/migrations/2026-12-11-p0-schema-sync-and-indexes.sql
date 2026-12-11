-- =============================================================================
-- Migration: 2026-12-11 - P0 schema sync and performance/uniqueness indexes
-- Safe & idempotent: uses IF NOT EXISTS and pg_constraint guards.
-- =============================================================================

SET client_encoding = 'UTF8';

BEGIN;

SET LOCAL search_path = public;

ALTER TABLE public.benhnhan
    ADD COLUMN IF NOT EXISTS noi_lam_viec VARCHAR(255);

ALTER TABLE public.loainghiemphap
    ADD COLUMN IF NOT EXISTS la_can_nguyen_khac BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE public.loainghiemphap
SET la_can_nguyen_khac = TRUE
WHERE ten_nghiem_phap = 'Căn nguyên khác'
  AND la_can_nguyen_khac = FALSE;

ALTER TABLE public.chitietketquanghiemphap
    ADD COLUMN IF NOT EXISTS la_can_nguyen_khac BOOLEAN NOT NULL DEFAULT FALSE;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_nghiemphap_phanloai') THEN
        ALTER TABLE public.loainghiemphap
            ADD CONSTRAINT uq_nghiemphap_phanloai UNIQUE (ma_nghiem_phap, la_can_nguyen_khac);
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_kqnp_phanloai') THEN
        ALTER TABLE public.chitietketquanghiemphap
            ADD CONSTRAINT fk_kqnp_phanloai FOREIGN KEY (loai_nghiem_phap, la_can_nguyen_khac)
            REFERENCES public.loainghiemphap (ma_nghiem_phap, la_can_nguyen_khac) ON DELETE RESTRICT;
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_kqnp_can_nguyen_detail') THEN
        ALTER TABLE public.chitietketquanghiemphap
            ADD CONSTRAINT ck_kqnp_can_nguyen_detail CHECK (
                ((la_can_nguyen_khac IS TRUE) AND can_nguyen_khac_ten IS NOT NULL AND btrim(can_nguyen_khac_ten) <> '')
                OR (NOT (la_can_nguyen_khac IS TRUE) AND can_nguyen_khac_ten IS NULL)
            );
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_nguoi_so_dien_thoai
    ON public.nguoi (so_dien_thoai);

CREATE INDEX IF NOT EXISTS idx_notifications_account_reference
    ON public.notifications (ma_tai_khoan, reference_id)
    WHERE reference_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_notifications_uas7_daily
    ON public.notifications (ma_tai_khoan, reference_id)
    WHERE reference_id LIKE 'uas7:%';

COMMIT;
