-- =============================================================================
-- Migration: 2026-12-07 - Repair UTF-8 Vietnamese text in init.sql seed tables
-- Safe & idempotent: updates only canonical seed records by primary/unique key.
-- Run with: PGCLIENTENCODING=UTF8 psql "$DATABASE_URL" -f sql/migrations/2026-12-07-fix-utf8-seed-text.sql
-- =============================================================================

SET client_encoding = 'UTF8';

BEGIN;

SET LOCAL search_path = public;

-- 1. Vai tro
INSERT INTO public.vaitro (ten_vai_tro, ten_hien_thi, mo_ta_vai_tro)
VALUES
    ('admin', 'Quản trị viên', 'Toàn quyền quản lý hệ thống'),
    ('bac_si', 'Bác sĩ', 'Khám bệnh, kê đơn, ghi nhận kết quả'),
    ('dieu_duong', 'Điều dưỡng', 'Hỗ trợ bác sĩ, ghi nhận dấu hiệu sinh tồn'),
    ('benh_nhan', 'Bệnh nhân', 'Xem hồ sơ, nhật ký theo dõi')
ON CONFLICT (ten_vai_tro) DO UPDATE
SET ten_hien_thi = EXCLUDED.ten_hien_thi,
    mo_ta_vai_tro = EXCLUDED.mo_ta_vai_tro;

-- 2. Form Templates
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
ON CONFLICT (template_id) DO UPDATE
SET ten_bieu_mau = EXCLUDED.ten_bieu_mau,
    mo_ta = EXCLUDED.mo_ta;

-- 3. Form Sections
INSERT INTO public.form_sections (
    section_id, template_id, tieu_de, mo_ta, doi_tuong_dien, thu_tu, bat_buoc
) VALUES
    ('sec-patient-1', 'tmpl-urticaria-v1', 'Thông tin triệu chứng (Bệnh nhân)', 'Bệnh nhân tự khai báo các dấu hiệu khởi phát', 'patient', 1, TRUE),
    ('sec-patdoc-2',  'tmpl-urticaria-v1', 'Tư liệu tổn thương (Chung)', 'Bệnh nhân hoặc bác sĩ đính kèm ảnh bổ sung', 'patdoc', 2, FALSE),
    ('sec-doctor-3',  'tmpl-urticaria-v1', 'Đánh giá chuyên môn (Bác sĩ)', 'Chỉ bác sĩ điền sau khi thăm khám', 'doctor', 3, TRUE),
    ('sec-acute-patient-1', 'tmpl-urticaria-acute-v1', 'Triệu chứng cấp tính & Dị nguyên (Bệnh nhân)', 'Khai báo đợt nổi mề đay dưới 6 tuần', 'patient', 1, TRUE),
    ('sec-acute-patdoc-2',  'tmpl-urticaria-acute-v1', 'Hình ảnh tổn thương da (Chung)', 'Đính kèm ảnh vùng sẩn phù/phù mạch hiện tại', 'patdoc', 2, FALSE),
    ('sec-acute-doctor-3',  'tmpl-urticaria-acute-v1', 'Kết luận & Hướng xử trí (Bác sĩ)', 'Đánh giá mức độ cấp tính và chỉ định điều trị', 'doctor', 3, TRUE)
ON CONFLICT (section_id) DO UPDATE
SET tieu_de = EXCLUDED.tieu_de,
    mo_ta = EXCLUDED.mo_ta;

-- 4. Form Questions (roots + child branching questions)
INSERT INTO public.form_questions (
    question_id, section_id, noi_dung_cau_hoi, loai_cau_hoi,
    cho_phep_anh, bat_buoc, thu_tu, goi_y_nhap, huong_dan_phu,
    parent_question_id, show_if_answer, condition_rules, so_anh_toi_da
) VALUES
    ('q-onset-date', 'sec-patient-1', 'Ngày khởi phát đợt nổi mề đay', 'date', FALSE, TRUE, 1, 'YYYY-MM-DD', 'Nhập ngày theo định dạng YYYY-MM-DD', NULL, NULL, NULL, NULL),
    ('q-itch-days', 'sec-patient-1', 'Số ngày ngứa liên tục gần đây', 'number', FALSE, TRUE, 2, 'Ví dụ: 5', 'Nhập số nguyên dương', NULL, NULL, NULL, NULL),
    ('q-has-rash', 'sec-patient-1', 'Bạn có đang nổi mẩn đỏ / sẩn phù trên da không?', 'radio', TRUE, TRUE, 3, NULL, NULL, NULL, NULL, NULL, 2),
    ('q-triggers', 'sec-patient-1', 'Yếu tố nghi ngờ khởi phát', 'checkbox', FALSE, FALSE, 6, NULL, NULL, NULL, NULL, NULL, NULL),
    ('q-extra-photo', 'sec-patdoc-2', 'Ảnh vùng da cần theo dõi thêm', 'image_upload', TRUE, FALSE, 1, NULL, 'Tối đa 3 ảnh', NULL, NULL, NULL, 3),
    ('q-doctor-diagnosis', 'sec-doctor-3', 'Kết luận phân loại lâm sàng', 'text', FALSE, TRUE, 1, 'Nhập chẩn đoán sơ bộ', NULL, NULL, NULL, NULL, NULL),
    ('q-acute-onset-date', 'sec-acute-patient-1', 'Ngày bắt đầu xuất hiện triệu chứng đợt này', 'date', FALSE, TRUE, 1, 'YYYY-MM-DD', 'Nhập ngày theo định dạng YYYY-MM-DD', NULL, NULL, NULL, NULL),
    ('q-acute-has-rash', 'sec-acute-patient-1', 'Hiện tại bạn có đang nổi sẩn phù hoặc sưng môi/mí mắt không?', 'radio', TRUE, TRUE, 2, NULL, NULL, NULL, NULL, NULL, 2),
    ('q-acute-triggers', 'sec-acute-patient-1', 'Tác nhân nghi ngờ tiếp xúc trước khi khởi phát', 'checkbox', FALSE, FALSE, 4, NULL, NULL, NULL, NULL, NULL, NULL),
    ('q-acute-extra-photo', 'sec-acute-patdoc-2', 'Ảnh bổ sung vùng da tổn thương', 'image_upload', TRUE, FALSE, 1, NULL, 'Tối đa 3 ảnh', NULL, NULL, NULL, 3),
    ('q-acute-doctor-diagnosis', 'sec-acute-doctor-3', 'Chẩn đoán lâm sàng mề đay cấp', 'text', FALSE, TRUE, 1, 'Nhập chẩn đoán sơ bộ mề đay cấp', NULL, NULL, NULL, NULL, NULL)
ON CONFLICT (question_id) DO UPDATE
SET noi_dung_cau_hoi = EXCLUDED.noi_dung_cau_hoi,
    goi_y_nhap = EXCLUDED.goi_y_nhap,
    huong_dan_phu = EXCLUDED.huong_dan_phu;

INSERT INTO public.form_questions (
    question_id, section_id, noi_dung_cau_hoi, loai_cau_hoi,
    cho_phep_anh, bat_buoc, thu_tu, goi_y_nhap, huong_dan_phu,
    parent_question_id, show_if_answer, condition_rules, so_anh_toi_da
) VALUES
    ('q-rash-severity', 'sec-patient-1', 'Mức độ lan rộng của vùng sẩn phù', 'radio', FALSE, TRUE, 4, NULL, NULL, 'q-has-rash', '"yes"'::jsonb, NULL, NULL),
    ('q-rash-note', 'sec-patient-1', 'Mô tả chi tiết các vùng sẩn phù nặng', 'text', FALSE, TRUE, 5, 'Ví dụ: Lan ra mặt, cổ và hai cánh tay', NULL, 'q-rash-severity', '"severe"'::jsonb, NULL, NULL),
    ('q-acute-rash-note', 'sec-acute-patient-1', 'Mô tả vị trí và diễn tiến vùng sẩn phù/phù mạch', 'text', FALSE, TRUE, 3, 'Ví dụ: Sẩn phù hai cánh tay sau ăn 30 phút', NULL, 'q-acute-has-rash', '"yes"'::jsonb, NULL, NULL)
ON CONFLICT (question_id) DO UPDATE
SET noi_dung_cau_hoi = EXCLUDED.noi_dung_cau_hoi,
    goi_y_nhap = EXCLUDED.goi_y_nhap,
    huong_dan_phu = EXCLUDED.huong_dan_phu;

-- 5. Form Question Options
INSERT INTO public.form_question_options (
    option_id, question_id, gia_tri_lua_chon, nhan_hien_thi, kich_hoat_tai_anh, thu_tu
) VALUES
    ('opt-rash-yes',    'q-has-rash',      'yes',     'Có nổi mẩn',            TRUE,  1),
    ('opt-rash-no',     'q-has-rash',      'no',      'Không nổi mẩn',         FALSE, 2),
    ('opt-sev-mild',    'q-rash-severity', 'mild',    'Nhẹ (1 vùng)',          FALSE, 1),
    ('opt-sev-severe',  'q-rash-severity', 'severe',  'Nặng (nhiều vùng)',     FALSE, 2),
    ('opt-trig-food',   'q-triggers',      'food',    'Thực phẩm',             FALSE, 1),
    ('opt-trig-weather','q-triggers',      'weather', 'Thời tiết lạnh/nóng',   FALSE, 2),
    ('opt-trig-drug',   'q-triggers',      'drug',    'Thuốc điều trị',        TRUE,  3),
    ('opt-acute-rash-yes',   'q-acute-has-rash', 'yes',    'Có nổi sẩn phù / sưng nề', TRUE,  1),
    ('opt-acute-rash-no',    'q-acute-has-rash', 'no',     'Hiện đã lặn',              FALSE, 2),
    ('opt-acute-trig-food',  'q-acute-triggers', 'food',   'Thực phẩm / Hải sản',      FALSE, 1),
    ('opt-acute-trig-drug',  'q-acute-triggers', 'drug',   'Thuốc mới sử dụng',        TRUE,  2),
    ('opt-acute-trig-insect','q-acute-triggers', 'insect', 'Côn trùng đốt',            FALSE, 3)
ON CONFLICT (option_id) DO UPDATE
SET nhan_hien_thi = EXCLUDED.nhan_hien_thi;

-- 6. Classify Questions & Options
INSERT INTO public.classify_questions (
    classify_question_id, noi_dung_cau_hoi, thu_tu, default_template_id, dang_hoat_dong
) VALUES
    ('cq-1', 'Triệu chứng chính bạn đang gặp phải là gì?', 1, 'tmpl-urticaria-v1', TRUE),
    ('cq-2', 'Thời gian xuất hiện triệu chứng lần này?',   2, 'tmpl-urticaria-v1', TRUE)
ON CONFLICT (classify_question_id) DO UPDATE
SET noi_dung_cau_hoi = EXCLUDED.noi_dung_cau_hoi;

INSERT INTO public.classify_question_options (
    classify_option_id, classify_question_id, gia_tri_lua_chon,
    nhan_hien_thi, target_template_id, thu_tu, uu_tien_phan_loai
) VALUES
    ('opt-cq-1', 'cq-1', 'urticaria_rash',     'Nổi mẩn đỏ, sẩn phù, ngứa da (Mề đay)', 'tmpl-urticaria-v1',       1, 1),
    ('opt-cq-2', 'cq-1', 'urticaria_followup', 'Tái khám theo dõi diễn tiến mề đay',    'tmpl-urticaria-v1',       2, 1),
    ('opt-cq-3', 'cq-2', 'acute_lt_6w',        'Dưới 6 tuần (Cấp tính)',                'tmpl-urticaria-acute-v1', 1, 10),
    ('opt-cq-4', 'cq-2', 'chronic_gte_6w',     'Từ 6 tuần trở lên (Mãn tính)',          'tmpl-urticaria-v1',       2, 10)
ON CONFLICT (classify_option_id) DO UPDATE
SET nhan_hien_thi = EXCLUDED.nhan_hien_thi;

COMMIT;
