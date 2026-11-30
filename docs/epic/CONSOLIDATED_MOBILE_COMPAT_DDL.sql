-- =============================================================================
-- DrMayDayBackend — CONSOLIDATED MOBILE COMPATIBILITY DDL (Wave 2–5)
-- Target DBMS: PostgreSQL 16
-- Design Source: Epic 03 (ADR-0001: Hybrid Dynamic Form + Subtype/Visit Bridge)
--
-- Hướng dẫn tích hợp cho Task 04 (Wave 2):
--   1. Sau khi Task 02 (Wave 1) đã merge (mở nullable cho tepdinhkem.ma_ho_so),
--      chèn toàn bộ nội dung file này vào cuối `sql/init.sql` NGAY TRƯỚC dòng `COMMIT;`.
--   2. Lệnh `ALTER TABLE public.tepdinhkem ALTER COLUMN ma_ho_so DROP NOT NULL;`
--      dưới đây là idempotent trên PostgreSQL 16, đảm bảo script chạy độc lập an toàn.
--   3. Các nhánh Wave 3, Wave 4 và Wave 5 tái sử dụng trực tiếp schema này,
--      TUYỆT ĐỐI không chỉnh sửa lại `sql/init.sql` để tránh xung đột nhánh song song.
-- =============================================================================

-- Đảm bảo idempotent với thay đổi của Task 02 (Wave 1): cho phép upload ảnh bước 1 chưa gắn hồ sơ
ALTER TABLE public.tepdinhkem
    ALTER COLUMN ma_ho_so DROP NOT NULL;


-- =============================================================================
-- PHẦN 1: BIỂU MẪU ĐỘNG 4 TẦNG, PHÂN LOẠI & LIÊN KẾT ẢNH 2 PHA (Wave 2 & Wave 3)
-- =============================================================================

CREATE TABLE public.form_templates (
    template_id        VARCHAR(100) NOT NULL,
    ten_bieu_mau       VARCHAR(255) NOT NULL,
    mo_ta              TEXT,
    phien_ban          VARCHAR(50)  NOT NULL DEFAULT '1',
    loai_benh_an       TEXT         NOT NULL,
    dang_hoat_dong     BOOLEAN      NOT NULL DEFAULT TRUE,
    thoi_diem_tao      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_form_templates PRIMARY KEY (template_id),
    CONSTRAINT ck_form_templates_id CHECK (btrim(template_id) <> ''),
    CONSTRAINT ck_form_templates_ten CHECK (btrim(ten_bieu_mau) <> ''),
    CONSTRAINT ck_form_templates_phien_ban CHECK (btrim(phien_ban) <> ''),
    CONSTRAINT ck_form_templates_loai_benh_an CHECK (loai_benh_an IN ('CAP', 'MAN'))
);

CREATE TABLE public.form_sections (
    section_id         VARCHAR(100) NOT NULL,
    template_id        VARCHAR(100) NOT NULL,
    tieu_de            VARCHAR(255) NOT NULL,
    mo_ta              TEXT,
    doi_tuong_dien     VARCHAR(20)  NOT NULL,
    thu_tu             INTEGER      NOT NULL DEFAULT 1,
    bat_buoc           BOOLEAN      NOT NULL DEFAULT FALSE,
    thoi_diem_tao      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_form_sections PRIMARY KEY (section_id),
    CONSTRAINT fk_form_sections_template FOREIGN KEY (template_id)
        REFERENCES public.form_templates (template_id) ON DELETE CASCADE,
    CONSTRAINT ck_form_sections_id CHECK (btrim(section_id) <> ''),
    CONSTRAINT ck_form_sections_tieu_de CHECK (btrim(tieu_de) <> ''),
    CONSTRAINT ck_form_sections_doi_tuong CHECK (
        doi_tuong_dien IN ('patient', 'doctor', 'patdoc')
    ),
    CONSTRAINT ck_form_sections_thu_tu CHECK (thu_tu >= 0)
);

CREATE TABLE public.form_questions (
    question_id        VARCHAR(100) NOT NULL,
    section_id         VARCHAR(100) NOT NULL,
    noi_dung_cau_hoi   TEXT         NOT NULL,
    loai_cau_hoi       VARCHAR(30)  NOT NULL,
    cho_phep_anh       BOOLEAN      NOT NULL DEFAULT FALSE,
    bat_buoc           BOOLEAN      NOT NULL DEFAULT FALSE,
    thu_tu             INTEGER      NOT NULL DEFAULT 1,
    goi_y_nhap         VARCHAR(255),
    huong_dan_phu      TEXT,
    parent_question_id VARCHAR(100),
    show_if_answer     JSONB,
    condition_rules    JSONB,
    so_anh_toi_da      INTEGER,
    thoi_diem_tao      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_form_questions PRIMARY KEY (question_id),
    CONSTRAINT fk_form_questions_section FOREIGN KEY (section_id)
        REFERENCES public.form_sections (section_id) ON DELETE CASCADE,
    CONSTRAINT fk_form_questions_parent FOREIGN KEY (parent_question_id)
        REFERENCES public.form_questions (question_id) ON DELETE SET NULL,
    CONSTRAINT ck_form_questions_id CHECK (btrim(question_id) <> ''),
    CONSTRAINT ck_form_questions_noi_dung CHECK (btrim(noi_dung_cau_hoi) <> ''),
    CONSTRAINT ck_form_questions_loai CHECK (
        loai_cau_hoi IN ('text', 'number', 'date', 'radio', 'checkbox', 'image_upload')
    ),
    CONSTRAINT ck_form_questions_thu_tu CHECK (thu_tu >= 0),
    CONSTRAINT ck_form_questions_max_images CHECK (
        so_anh_toi_da IS NULL OR so_anh_toi_da > 0
    ),
    CONSTRAINT ck_form_questions_khong_tu_tham_chieu CHECK (
        parent_question_id IS NULL OR parent_question_id <> question_id
    )
);

CREATE TABLE public.form_question_options (
    option_id            VARCHAR(100) NOT NULL,
    question_id          VARCHAR(100) NOT NULL,
    gia_tri_lua_chon     VARCHAR(150) NOT NULL,
    nhan_hien_thi        VARCHAR(255) NOT NULL,
    kich_hoat_tai_anh    BOOLEAN      NOT NULL DEFAULT FALSE,
    thu_tu               INTEGER      NOT NULL DEFAULT 1,

    CONSTRAINT pk_form_question_options PRIMARY KEY (option_id),
    CONSTRAINT uq_form_options_question_val UNIQUE (question_id, gia_tri_lua_chon),
    CONSTRAINT fk_form_options_question FOREIGN KEY (question_id)
        REFERENCES public.form_questions (question_id) ON DELETE CASCADE,
    CONSTRAINT ck_form_options_id CHECK (btrim(option_id) <> ''),
    CONSTRAINT ck_form_options_gia_tri CHECK (btrim(gia_tri_lua_chon) <> ''),
    CONSTRAINT ck_form_options_nhan CHECK (btrim(nhan_hien_thi) <> ''),
    CONSTRAINT ck_form_options_thu_tu CHECK (thu_tu >= 0)
);

CREATE TABLE public.classify_questions (
    classify_question_id VARCHAR(100) NOT NULL,
    noi_dung_cau_hoi     TEXT         NOT NULL,
    thu_tu               INTEGER      NOT NULL DEFAULT 1,
    default_template_id  VARCHAR(100),
    dang_hoat_dong       BOOLEAN      NOT NULL DEFAULT TRUE,

    CONSTRAINT pk_classify_questions PRIMARY KEY (classify_question_id),
    CONSTRAINT fk_classify_questions_template FOREIGN KEY (default_template_id)
        REFERENCES public.form_templates (template_id) ON DELETE SET NULL,
    CONSTRAINT ck_classify_questions_id CHECK (btrim(classify_question_id) <> ''),
    CONSTRAINT ck_classify_questions_noi_dung CHECK (btrim(noi_dung_cau_hoi) <> ''),
    CONSTRAINT ck_classify_questions_thu_tu CHECK (thu_tu >= 0)
);

CREATE TABLE public.classify_question_options (
    classify_option_id   VARCHAR(100) NOT NULL,
    classify_question_id VARCHAR(100) NOT NULL,
    gia_tri_lua_chon     VARCHAR(150) NOT NULL,
    nhan_hien_thi        VARCHAR(255) NOT NULL,
    target_template_id   VARCHAR(100),
    thu_tu               INTEGER      NOT NULL DEFAULT 1,
    uu_tien_phan_loai    INTEGER      NOT NULL DEFAULT 0,

    CONSTRAINT pk_classify_question_options PRIMARY KEY (classify_option_id),
    CONSTRAINT uq_classify_options_question_val UNIQUE (classify_question_id, gia_tri_lua_chon),
    CONSTRAINT fk_classify_options_question FOREIGN KEY (classify_question_id)
        REFERENCES public.classify_questions (classify_question_id) ON DELETE CASCADE,
    CONSTRAINT fk_classify_options_template FOREIGN KEY (target_template_id)
        REFERENCES public.form_templates (template_id) ON DELETE SET NULL,
    CONSTRAINT ck_classify_options_id CHECK (btrim(classify_option_id) <> ''),
    CONSTRAINT ck_classify_options_gia_tri CHECK (btrim(gia_tri_lua_chon) <> ''),
    CONSTRAINT ck_classify_options_nhan CHECK (btrim(nhan_hien_thi) <> ''),
    CONSTRAINT ck_classify_options_thu_tu CHECK (thu_tu >= 0)
);


-- =============================================================================
-- PHẦN 2: MỞ RỘNG HOSOBENHAN & BẢNG CÂU TRẢ LỜI / ẢNH CÂU TRẢ LỜI (Wave 2 & 3)
-- =============================================================================

ALTER TABLE public.hosobenhan
    ADD COLUMN template_id           VARCHAR(100),
    ADD COLUMN ma_bac_si_phu_trach   BIGINT,
    ADD COLUMN dan_do                TEXT,
    ADD COLUMN thoi_diem_tao         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN thoi_diem_cap_nhat    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN thoi_diem_hoan_tat    TIMESTAMPTZ;

ALTER TABLE public.hosobenhan
    ADD CONSTRAINT fk_hosobenhan_template FOREIGN KEY (template_id)
        REFERENCES public.form_templates (template_id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_hosobenhan_bac_si_phu_trach FOREIGN KEY (ma_bac_si_phu_trach)
        REFERENCES public.nhanvien (ma_nhan_vien) ON DELETE RESTRICT;

CREATE TABLE public.medical_record_answers (
    ma_cau_tra_loi     BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_ho_so           BIGINT       NOT NULL,
    question_id        VARCHAR(100) NOT NULL,
    question_option_id VARCHAR(100),
    noi_dung_tra_loi   TEXT,
    gia_tri_tra_loi    TEXT,
    thoi_diem_tao      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_medical_record_answers PRIMARY KEY (ma_cau_tra_loi),
    CONSTRAINT uq_mra_hoso_question UNIQUE (ma_ho_so, question_id),
    CONSTRAINT fk_mra_hosobenhan FOREIGN KEY (ma_ho_so)
        REFERENCES public.hosobenhan (ma_ho_so) ON DELETE CASCADE,
    CONSTRAINT fk_mra_question FOREIGN KEY (question_id)
        REFERENCES public.form_questions (question_id) ON DELETE RESTRICT,
    CONSTRAINT fk_mra_option FOREIGN KEY (question_option_id)
        REFERENCES public.form_question_options (option_id) ON DELETE SET NULL
);

-- ma_ho_so cho phép NULL để hỗ trợ QuestionItem.tsx gọi POST /api/v1/answer-images
-- trước khi POST /api/v1/medical-records khởi tạo ma_ho_so (ADR-0001).
CREATE TABLE public.answer_images (
    ma_anh_cau_tra_loi BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_ho_so           BIGINT,
    ma_tai_khoan       BIGINT       NOT NULL,
    question_id        VARCHAR(100) NOT NULL,
    option_value       VARCHAR(150),
    ma_tep_dinh_kem    BIGINT       NOT NULL,
    thoi_diem_tao      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_answer_images PRIMARY KEY (ma_anh_cau_tra_loi),
    CONSTRAINT fk_ansimg_hosobenhan FOREIGN KEY (ma_ho_so)
        REFERENCES public.hosobenhan (ma_ho_so) ON DELETE CASCADE,
    CONSTRAINT fk_ansimg_taikhoan FOREIGN KEY (ma_tai_khoan)
        REFERENCES public.taikhoan (ma_tai_khoan) ON DELETE CASCADE,
    CONSTRAINT fk_ansimg_question FOREIGN KEY (question_id)
        REFERENCES public.form_questions (question_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ansimg_tepdinhkem FOREIGN KEY (ma_tep_dinh_kem)
        REFERENCES public.tepdinhkem (ma_tep_dinh_kem) ON DELETE RESTRICT
);


-- =============================================================================
-- PHẦN 3: TƯƠNG THÍCH UAS7 & LESION 3 TẦNG (Wave 3 & Wave 4)
-- =============================================================================

-- UAS7: bổ sung ghi chú hằng ngày (note) và thời điểm tạo (created_at)
ALTER TABLE public.nhatkyuashangngay
    ADD COLUMN ghi_chu       TEXT,
    ADD COLUMN thoi_diem_tao TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- Lesion: gỡ 2 ràng buộc biconditional 'Khac' xung đột với chuỗi JSON context_tags + context_other
ALTER TABLE public.dottonthuongda
    DROP CONSTRAINT IF EXISTS ck_dottonthuongda_hoancanh;

ALTER TABLE public.vitritonthuong
    DROP CONSTRAINT IF EXISTS ck_vitritonthuong_hoancanh;

-- Lesion: mở rộng kiểu TEXT cho hoan_canh_xuat_hien (chứa mảng JSON context_tags không bị cắt ở 255 ký tự)
-- và mở khóa cho cả bệnh án CAP lẫn MAN qua cột ma_ho_so
ALTER TABLE public.dottonthuongda
    ALTER COLUMN hoan_canh_xuat_hien TYPE TEXT,
    ADD COLUMN ma_ho_so BIGINT;

ALTER TABLE public.dottonthuongda
    ADD CONSTRAINT fk_dottonthuongda_hoso_benhnhan FOREIGN KEY (ma_ho_so, ma_benh_nhan)
        REFERENCES public.hosobenhan (ma_ho_so, ma_benh_nhan) ON DELETE RESTRICT;

-- Lesion Location: mở rộng hoan_canh_xuat_hien sang TEXT và bổ sung cột mo_ta (description)
ALTER TABLE public.vitritonthuong
    ALTER COLUMN hoan_canh_xuat_hien TYPE TEXT,
    ADD COLUMN mo_ta TEXT;

-- Lesion Photo: bổ sung cột lưu URL ảnh đã khoanh vùng từ AI Predict (annotated_url)
ALTER TABLE public.anhchuptonthuong
    ADD COLUMN url_anh_phan_tich VARCHAR(500);


-- =============================================================================
-- PHẦN 4: MỞ RỘNG ĐƠN THUỐC & BẢNG YÊU CẦU XÉT NGHIỆM ĐỘC LẬP (Wave 4)
-- =============================================================================

-- Prescription: bổ sung tần suất dùng (frequency) và hướng dẫn sử dụng (instruction)
ALTER TABLE public.chitietdonthuoc
    ADD COLUMN tan_suat_dung     VARCHAR(100),
    ADD COLUMN huong_dan_su_dung TEXT;

ALTER TABLE public.chitietdonthuoc
    ADD CONSTRAINT ck_ctdt_tan_suat_dung CHECK (
        tan_suat_dung IS NULL OR btrim(tan_suat_dung) <> ''
    );

-- Lab Request: tách độc lập với ketquacanlamsang để phục vụ danh sách hạng mục tự do trên Mobile
CREATE TABLE public.lab_requests (
    ma_phieu_yeu_cau_xn BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_ho_so            BIGINT      NOT NULL,
    ma_bac_si_chi_dinh  BIGINT,
    ghi_chu             TEXT,
    thoi_diem_tao       TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_lab_requests PRIMARY KEY (ma_phieu_yeu_cau_xn),
    CONSTRAINT fk_lab_requests_hosobenhan FOREIGN KEY (ma_ho_so)
        REFERENCES public.hosobenhan (ma_ho_so) ON DELETE RESTRICT,
    CONSTRAINT fk_lab_requests_bacsi FOREIGN KEY (ma_bac_si_chi_dinh)
        REFERENCES public.nhanvien (ma_nhan_vien) ON DELETE RESTRICT
);

CREATE TABLE public.lab_request_items (
    ma_hang_muc_xn       BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_phieu_yeu_cau_xn  BIGINT       NOT NULL,
    ten_xet_nghiem       VARCHAR(255) NOT NULL,
    mo_ta                TEXT,
    gia_tri_ket_qua      TEXT,
    ghi_chu_ket_qua      TEXT,
    ma_bac_si_ket_luan   BIGINT,
    thoi_diem_co_ket_qua TIMESTAMPTZ,
    thoi_diem_tao        TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_lab_request_items PRIMARY KEY (ma_hang_muc_xn),
    CONSTRAINT fk_lab_items_request FOREIGN KEY (ma_phieu_yeu_cau_xn)
        REFERENCES public.lab_requests (ma_phieu_yeu_cau_xn) ON DELETE CASCADE,
    CONSTRAINT fk_lab_items_bacsi FOREIGN KEY (ma_bac_si_ket_luan)
        REFERENCES public.nhanvien (ma_nhan_vien) ON DELETE RESTRICT,
    CONSTRAINT ck_lab_items_ten CHECK (btrim(ten_xet_nghiem) <> '')
);


-- =============================================================================
-- PHẦN 5: THIẾT BỊ NHẬN PUSH (FCM) & HỘP THƯ THÔNG BÁO (Wave 5)
-- =============================================================================

CREATE TABLE public.device_tokens (
    ma_device_token    BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_tai_khoan       BIGINT       NOT NULL,
    fcm_token          VARCHAR(512) NOT NULL,
    device_type        VARCHAR(20)  NOT NULL,
    thoi_diem_tao      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_device_tokens PRIMARY KEY (ma_device_token),
    CONSTRAINT uq_device_tokens_account_token UNIQUE (ma_tai_khoan, fcm_token),
    CONSTRAINT fk_device_tokens_taikhoan FOREIGN KEY (ma_tai_khoan)
        REFERENCES public.taikhoan (ma_tai_khoan) ON DELETE CASCADE,
    CONSTRAINT ck_device_tokens_fcm CHECK (btrim(fcm_token) <> ''),
    CONSTRAINT ck_device_tokens_type CHECK (device_type IN ('android', 'ios'))
);

CREATE TABLE public.notifications (
    ma_thong_bao       BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_tai_khoan       BIGINT       NOT NULL,
    tieu_de            VARCHAR(255) NOT NULL,
    noi_dung           TEXT         NOT NULL,
    loai_thong_bao     VARCHAR(30)  NOT NULL,
    reference_id       VARCHAR(150),
    da_doc             BOOLEAN      NOT NULL DEFAULT FALSE,
    thoi_diem_tao      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_notifications PRIMARY KEY (ma_thong_bao),
    CONSTRAINT fk_notifications_taikhoan FOREIGN KEY (ma_tai_khoan)
        REFERENCES public.taikhoan (ma_tai_khoan) ON DELETE CASCADE,
    CONSTRAINT ck_notifications_tieu_de CHECK (btrim(tieu_de) <> ''),
    CONSTRAINT ck_notifications_noi_dung CHECK (btrim(noi_dung) <> ''),
    CONSTRAINT ck_notifications_loai CHECK (
        loai_thong_bao IN ('appointment', 'lab_result', 'general')
    )
);


-- =============================================================================
-- PHẦN 6: CHỈ MỤC (INDEXES) & TRIGGER CẬP NHẬT THỜI GIAN
-- =============================================================================

CREATE INDEX idx_form_sections_template_order
    ON public.form_sections (template_id, thu_tu);

CREATE INDEX idx_form_questions_section_order
    ON public.form_questions (section_id, thu_tu);

CREATE INDEX idx_form_questions_parent
    ON public.form_questions (parent_question_id)
    WHERE parent_question_id IS NOT NULL;

CREATE INDEX idx_form_options_question_order
    ON public.form_question_options (question_id, thu_tu);

CREATE INDEX idx_classify_options_question_order
    ON public.classify_question_options (classify_question_id, thu_tu);

CREATE INDEX idx_hosobenhan_trang_thai
    ON public.hosobenhan (trang_thai);

CREATE INDEX idx_hosobenhan_bac_si_phu_trach
    ON public.hosobenhan (ma_bac_si_phu_trach)
    WHERE ma_bac_si_phu_trach IS NOT NULL;

CREATE INDEX idx_hosobenhan_template
    ON public.hosobenhan (template_id)
    WHERE template_id IS NOT NULL;

CREATE INDEX idx_mra_ma_ho_so
    ON public.medical_record_answers (ma_ho_so);

CREATE INDEX idx_ansimg_hoso_question
    ON public.answer_images (ma_ho_so, question_id)
    WHERE ma_ho_so IS NOT NULL;

CREATE INDEX idx_ansimg_draft_account_question
    ON public.answer_images (ma_tai_khoan, question_id)
    WHERE ma_ho_so IS NULL;

CREATE INDEX idx_ansimg_tepdinhkem
    ON public.answer_images (ma_tep_dinh_kem);

CREATE INDEX idx_dottonthuong_ma_ho_so
    ON public.dottonthuongda (ma_ho_so)
    WHERE ma_ho_so IS NOT NULL;

CREATE INDEX idx_lab_requests_ma_ho_so
    ON public.lab_requests (ma_ho_so, thoi_diem_tao DESC);

CREATE INDEX idx_lab_items_ma_phieu
    ON public.lab_request_items (ma_phieu_yeu_cau_xn);

CREATE INDEX idx_device_tokens_taikhoan
    ON public.device_tokens (ma_tai_khoan);

CREATE INDEX idx_notifications_taikhoan_created
    ON public.notifications (ma_tai_khoan, thoi_diem_tao DESC);

CREATE TRIGGER trg_form_templates_cap_nhat
    BEFORE UPDATE ON public.form_templates FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_form_sections_cap_nhat
    BEFORE UPDATE ON public.form_sections FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_form_questions_cap_nhat
    BEFORE UPDATE ON public.form_questions FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_hosobenhan_cap_nhat
    BEFORE UPDATE ON public.hosobenhan FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_mra_cap_nhat
    BEFORE UPDATE ON public.medical_record_answers FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_lab_requests_cap_nhat
    BEFORE UPDATE ON public.lab_requests FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_lab_request_items_cap_nhat
    BEFORE UPDATE ON public.lab_request_items FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_device_tokens_cap_nhat
    BEFORE UPDATE ON public.device_tokens FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');

CREATE TRIGGER trg_notifications_cap_nhat
    BEFORE UPDATE ON public.notifications FOR EACH ROW
    EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


-- =============================================================================
-- PHẦN 7: DỮ LIỆU KHỞI TẠO BIỂU MẪU ĐỘNG & CÂU HỎI PHÂN LOẠI CHUẨN MOBILE
-- =============================================================================

INSERT INTO public.form_templates (
    template_id, ten_bieu_mau, mo_ta, phien_ban, loai_benh_an, dang_hoat_dong
) VALUES
    (
        'tmpl-urticaria-v1',
        'Phiếu khám Mề đay mãn tính',
        'Mẫu khai báo triệu chứng và đánh giá lâm sàng 4 tầng cho bệnh nhân mề đay từ 6 tuần trở lên',
        '1',
        'MAN',
        TRUE
    ),
    (
        'tmpl-urticaria-acute-v1',
        'Phiếu khám Mề đay cấp tính',
        'Mẫu khai báo triệu chứng và sàng lọc yếu tố khởi phát cho đợt mề đay dưới 6 tuần',
        '1',
        'CAP',
        TRUE
    )
ON CONFLICT (template_id) DO NOTHING;

-- Sections của tmpl-urticaria-v1 (MAN) và tmpl-urticaria-acute-v1 (CAP)
INSERT INTO public.form_sections (
    section_id, template_id, tieu_de, mo_ta, doi_tuong_dien, thu_tu, bat_buoc
) VALUES
    -- Mẫu Mạn tính (khớp 1:1 fixture templateMock.ts trên DrMayDayMobile)
    ('sec-patient-1', 'tmpl-urticaria-v1', 'Thông tin triệu chứng (Bệnh nhân)', 'Bệnh nhân tự khai báo các dấu hiệu khởi phát', 'patient', 1, TRUE),
    ('sec-patdoc-2',  'tmpl-urticaria-v1', 'Tư liệu tổn thương (Chung)', 'Bệnh nhân hoặc bác sĩ đính kèm ảnh bổ sung', 'patdoc', 2, FALSE),
    ('sec-doctor-3',  'tmpl-urticaria-v1', 'Đánh giá chuyên môn (Bác sĩ)', 'Chỉ bác sĩ điền sau khi thăm khám', 'doctor', 3, TRUE),
    -- Mẫu Cấp tính (CAP)
    ('sec-acute-patient-1', 'tmpl-urticaria-acute-v1', 'Triệu chứng cấp tính & Dị nguyên (Bệnh nhân)', 'Khai báo đợt nổi mề đay dưới 6 tuần', 'patient', 1, TRUE),
    ('sec-acute-patdoc-2',  'tmpl-urticaria-acute-v1', 'Hình ảnh tổn thương da (Chung)', 'Đính kèm ảnh vùng sẩn phù/phù mạch hiện tại', 'patdoc', 2, FALSE),
    ('sec-acute-doctor-3',  'tmpl-urticaria-acute-v1', 'Kết luận & Hướng xử trí (Bác sĩ)', 'Đánh giá mức độ cấp tính và chỉ định điều trị', 'doctor', 3, TRUE)
ON CONFLICT (section_id) DO NOTHING;

-- Questions gốc (không có parent_question_id) chèn trước để đảm bảo FK tự tham chiếu
INSERT INTO public.form_questions (
    question_id, section_id, noi_dung_cau_hoi, loai_cau_hoi,
    cho_phep_anh, bat_buoc, thu_tu, goi_y_nhap, huong_dan_phu,
    parent_question_id, show_if_answer, condition_rules, so_anh_toi_da
) VALUES
    -- Mẫu Mạn tính (tmpl-urticaria-v1)
    ('q-onset-date', 'sec-patient-1', 'Ngày khởi phát đợt nổi mề đay', 'date', FALSE, TRUE, 1, 'YYYY-MM-DD', 'Nhập ngày theo định dạng YYYY-MM-DD', NULL, NULL, NULL, NULL),
    ('q-itch-days', 'sec-patient-1', 'Số ngày ngứa liên tục gần đây', 'number', FALSE, TRUE, 2, 'Ví dụ: 5', 'Nhập số nguyên dương', NULL, NULL, NULL, NULL),
    ('q-has-rash', 'sec-patient-1', 'Bạn có đang nổi mẩn đỏ / sẩn phù trên da không?', 'radio', TRUE, TRUE, 3, NULL, NULL, NULL, NULL, NULL, 2),
    ('q-triggers', 'sec-patient-1', 'Yếu tố nghi ngờ khởi phát', 'checkbox', FALSE, FALSE, 6, NULL, NULL, NULL, NULL, NULL, NULL),
    ('q-extra-photo', 'sec-patdoc-2', 'Ảnh vùng da cần theo dõi thêm', 'image_upload', TRUE, FALSE, 1, NULL, 'Tối đa 3 ảnh', NULL, NULL, NULL, 3),
    ('q-doctor-diagnosis', 'sec-doctor-3', 'Kết luận phân loại lâm sàng', 'text', FALSE, TRUE, 1, 'Nhập chẩn đoán sơ bộ', NULL, NULL, NULL, NULL, NULL),
    -- Mẫu Cấp tính (tmpl-urticaria-acute-v1)
    ('q-acute-onset-date', 'sec-acute-patient-1', 'Ngày bắt đầu xuất hiện triệu chứng đợt này', 'date', FALSE, TRUE, 1, 'YYYY-MM-DD', 'Nhập ngày theo định dạng YYYY-MM-DD', NULL, NULL, NULL, NULL),
    ('q-acute-has-rash', 'sec-acute-patient-1', 'Hiện tại bạn có đang nổi sẩn phù hoặc sưng môi/mí mắt không?', 'radio', TRUE, TRUE, 2, NULL, NULL, NULL, NULL, NULL, 2),
    ('q-acute-triggers', 'sec-acute-patient-1', 'Tác nhân nghi ngờ tiếp xúc trước khi khởi phát', 'checkbox', FALSE, FALSE, 4, NULL, NULL, NULL, NULL, NULL, NULL),
    ('q-acute-extra-photo', 'sec-acute-patdoc-2', 'Ảnh bổ sung vùng da tổn thương', 'image_upload', TRUE, FALSE, 1, NULL, 'Tối đa 3 ảnh', NULL, NULL, NULL, 3),
    ('q-acute-doctor-diagnosis', 'sec-acute-doctor-3', 'Chẩn đoán lâm sàng mề đay cấp', 'text', FALSE, TRUE, 1, 'Nhập chẩn đoán sơ bộ mề đay cấp', NULL, NULL, NULL, NULL, NULL)
ON CONFLICT (question_id) DO NOTHING;

-- Questions con rẽ nhánh (có parent_question_id)
INSERT INTO public.form_questions (
    question_id, section_id, noi_dung_cau_hoi, loai_cau_hoi,
    cho_phep_anh, bat_buoc, thu_tu, goi_y_nhap, huong_dan_phu,
    parent_question_id, show_if_answer, condition_rules, so_anh_toi_da
) VALUES
    ('q-rash-severity', 'sec-patient-1', 'Mức độ lan rộng của vùng sẩn phù', 'radio', FALSE, TRUE, 4, NULL, NULL, 'q-has-rash', '"yes"'::jsonb, NULL, NULL),
    ('q-rash-note', 'sec-patient-1', 'Mô tả chi tiết các vùng sẩn phù nặng', 'text', FALSE, TRUE, 5, 'Ví dụ: Lan ra mặt, cổ và hai cánh tay', NULL, 'q-rash-severity', '"severe"'::jsonb, NULL, NULL),
    ('q-acute-rash-note', 'sec-acute-patient-1', 'Mô tả vị trí và diễn tiến vùng sẩn phù/phù mạch', 'text', FALSE, TRUE, 3, 'Ví dụ: Sẩn phù hai cánh tay sau ăn 30 phút', NULL, 'q-acute-has-rash', '"yes"'::jsonb, NULL, NULL)
ON CONFLICT (question_id) DO NOTHING;

-- Options cho các câu hỏi radio/checkbox
INSERT INTO public.form_question_options (
    option_id, question_id, gia_tri_lua_chon, nhan_hien_thi, kich_hoat_tai_anh, thu_tu
) VALUES
    -- Options của tmpl-urticaria-v1
    ('opt-rash-yes',    'q-has-rash',      'yes',     'Có nổi mẩn',            TRUE,  1),
    ('opt-rash-no',     'q-has-rash',      'no',      'Không nổi mẩn',         FALSE, 2),
    ('opt-sev-mild',    'q-rash-severity', 'mild',    'Nhẹ (1 vùng)',          FALSE, 1),
    ('opt-sev-severe',  'q-rash-severity', 'severe',  'Nặng (nhiều vùng)',     FALSE, 2),
    ('opt-trig-food',   'q-triggers',      'food',    'Thực phẩm',             FALSE, 1),
    ('opt-trig-weather','q-triggers',      'weather', 'Thời tiết lạnh/nóng',   FALSE, 2),
    ('opt-trig-drug',   'q-triggers',      'drug',    'Thuốc điều trị',        TRUE,  3),
    -- Options của tmpl-urticaria-acute-v1
    ('opt-acute-rash-yes',   'q-acute-has-rash', 'yes',    'Có nổi sẩn phù / sưng nề', TRUE,  1),
    ('opt-acute-rash-no',    'q-acute-has-rash', 'no',     'Hiện đã lặn',              FALSE, 2),
    ('opt-acute-trig-food',  'q-acute-triggers', 'food',   'Thực phẩm / Hải sản',      FALSE, 1),
    ('opt-acute-trig-drug',  'q-acute-triggers', 'drug',   'Thuốc mới sử dụng',        TRUE,  2),
    ('opt-acute-trig-insect','q-acute-triggers', 'insect', 'Côn trùng đốt',            FALSE, 3)
ON CONFLICT (option_id) DO NOTHING;

-- Câu hỏi phân loại ban đầu (medrec01 / medrec02)
INSERT INTO public.classify_questions (
    classify_question_id, noi_dung_cau_hoi, thu_tu, default_template_id, dang_hoat_dong
) VALUES
    ('cq-1', 'Triệu chứng chính bạn đang gặp phải là gì?', 1, 'tmpl-urticaria-v1', TRUE),
    ('cq-2', 'Thời gian xuất hiện triệu chứng lần này?',   2, 'tmpl-urticaria-v1', TRUE)
ON CONFLICT (classify_question_id) DO NOTHING;

INSERT INTO public.classify_question_options (
    classify_option_id, classify_question_id, gia_tri_lua_chon,
    nhan_hien_thi, target_template_id, thu_tu, uu_tien_phan_loai
) VALUES
    ('opt-cq-1', 'cq-1', 'urticaria_rash',     'Nổi mẩn đỏ, sẩn phù, ngứa da (Mề đay)', 'tmpl-urticaria-v1',       1, 1),
    ('opt-cq-2', 'cq-1', 'urticaria_followup', 'Tái khám theo dõi diễn tiến mề đay',    'tmpl-urticaria-v1',       2, 1),
    ('opt-cq-3', 'cq-2', 'acute_lt_6w',        'Dưới 6 tuần (Cấp tính)',                'tmpl-urticaria-acute-v1', 1, 10),
    ('opt-cq-4', 'cq-2', 'chronic_gte_6w',     'Từ 6 tuần trở lên (Mãn tính)',          'tmpl-urticaria-v1',       2, 10)
ON CONFLICT (classify_option_id) DO NOTHING;
