-- P1 Wave 2: Constraints & indexes for topology department uniqueness and device token lookup
CREATE INDEX IF NOT EXISTS idx_device_tokens_fcm
    ON public.device_tokens (fcm_token);

CREATE UNIQUE INDEX IF NOT EXISTS uq_khoa_branch_name_ci
    ON public.khoa (ma_chi_nhanh, LOWER(BTRIM(ten_khoa)));
