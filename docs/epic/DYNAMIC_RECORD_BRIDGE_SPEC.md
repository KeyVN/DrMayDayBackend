# Đặc tả Kỹ thuật Liên Module: Cầu nối Lai Biểu mẫu động & Subtype/Phiên khám (`DYNAMIC_RECORD_BRIDGE_SPEC`)

- **Trạng thái**: `ready-for-agent`
- **Tài liệu nền**: [GLOSSARY.md](../../GLOSSARY.md), [ADR-0001](../adr/0001-hybrid-dynamic-record-bridge.md), [CONSOLIDATED_MOBILE_COMPAT_DDL.sql](./CONSOLIDATED_MOBILE_COMPAT_DDL.sql)

---

## Problem Statement

Ứng dụng `DrMayDayMobile` đã hoàn thiện giao diện và hợp đồng Zod theo đặc tả Slide APIs (biểu mẫu động 4 tầng, liên kết ảnh câu trả lời 2 pha, điều phối ca khám Bác sĩ, theo dõi UAS7, tổn thương da 3 tầng kèm AI Predict, phiếu yêu cầu xét nghiệm tự do, đơn thuốc điện tử và hộp thư thông báo FCM), nhưng đang phải bật cờ `USE_MOCK` trên các module do `DrMayDayBackend` chỉ mới triển khai 12+ bảng lâm sàng cột cứng với khóa ngoại hai chiều `DEFERRABLE INITIALLY DEFERRED`, cấu trúc phân trang/chi tiết xung đột trực tiếp trên `/api/v1/medical-records*`, lệch hệ quy chiếu định danh `user_id` (`taikhoan`) so với `person_id` (`nguoi`), và mã lỗi `403 -> "3102"` bị Mobile hiểu nhầm thành lỗi xung đột `'1010'`.

## Solution

Triển khai tầng **Hybrid Dynamic Form + Subtype/Visit Bridge** trên `DrMayDayBackend` mà **không sửa bất kỳ dòng code nào của `DrMayDayMobile`** và **bảo toàn 100% các API chuyên khoa cùng 514 unit/controller test hiện hữu**:
1. Bổ sung hệ bảng biểu mẫu động 4 tầng, câu hỏi phân loại, câu trả lời động và liên kết ảnh 2 pha (`answer_images`) gắn vào `hosobenhan`.
2. Tự động khởi tạo bản ghi cầu nối `Acute Urticaria Record` (`CAP`) hoặc `Chronic Urticaria Record` (`MAN`) khi tạo `Medical Record`, và tự động đảm bảo `Medical Visit` kèm bản ghi con cấp/mạn khi `Doctor` tiếp nhận (`claim`) hoặc kê `Prescription`.
3. Chuẩn hóa phản hồi trên `/api/v1/medical-records*`, `/api/v1/uas7/*`, `/api/v1/lesions*`, `/api/v1/lesion-locations*`, `/api/v1/lesion-photos*`, `/api/v1/lab-requests*`, `/api/v1/prescriptions*`, `/api/v1/device-tokens` và `/api/v1/notifications*` khớp tuyệt đối với các Zod schema của Mobile.
4. Ánh xạ nhất quán định danh `patient_id` (`ma_benh_nhan`) và `assigned_doctor_id` (`ma_tai_khoan` của bác sĩ phụ trách ở tầng JSON ↔ `ma_nhan_vien` ở tầng khóa ngoại DB), đồng thời chuẩn hóa mã lỗi HTTP `403` mặc định sang `"1009"`.

---

## User Stories

1. As a `Patient`, I want to fetch active `Template` definitions (`tmpl02`, `tmpl03`, `sec01`, `ques01`) with 4-tier sections, branching questions, and options, so that the mobile multi-step wizard renders under 500ms without schema errors.
2. As a `Patient`, I want to attach and detach `Media Attachment` items on a `Template Question` (`ansimg01`, `ansimg03`, `ansimg04`) even before my `Medical Record` is submitted, so that two-step image uploads work seamlessly during form entry and enforce `max_images` with code `1008`.
3. As a `Patient`, I want to answer `Classification Question` items (`medrec01`, `medrec02`) and receive the matching `Template` (`tmpl-urticaria-acute-v1` for `< 6 weeks`, `tmpl-urticaria-v1` for `>= 6 weeks`), so that my condition is routed to the right acute or chronic workflow.
4. As a `Patient`, I want to submit a new `Medical Record` (`medrec03`) as `pending` or `draft` with stripped `Record Answer` items, so that my answers and pre-linked `Answer Image Link` items are atomically bound to the new record and bridged to the required `CAP` or `MAN` subtype table.
5. As a `Patient`, I want to view my paginated `Medical Record` history (`medrec13`), summary card (`medrec06`), and full detail (`medrec05`/`medrec08`), and update answers (`medrec10`) while the record is not `completed` or `cancelled`, so that I can track and refine my submission.
6. As a `Doctor`, I want to filter the `Medical Record` queue (`medrec04`) by `status`, `assigned_doctor_id`, or `patient_id` (matching either numeric patient ID or patient name substring), so that I can find pending cases and patient history quickly.
7. As a `Doctor`, I want to atomically `claim` a `pending` `Medical Record` (`medrec07`), transitioning it to `in_progress` under my `assigned_doctor_id` while automatically creating the initial `Medical Visit` bridge, and receiving `1010` if another `Doctor` already claimed it.
8. As an assigned `Doctor`, I want to fill `doctor`/`patdoc` `Record Answer` items (`medrec10`) and `close` the `Medical Record` as `completed` or `cancelled` with `instructions` (`medrec11`), while unauthorized doctors are rejected with `1009` and already-closed cases reject edits with `1010`.
9. As a `Patient`, I want to check `UAS7` eligibility (`uas701`) and receive HTTP `200 { eligible: true, medical_record_id }` when I have an active chronic (`MAN`) record or `HTTP 200 { eligible: false }` otherwise, so that the `UAS7` tab never crashes with HTTP `400`.
10. As a `Patient` with an active chronic (`MAN`) record, I want to submit daily `HSS7`, `ISS7`, and `note` (`uas702`) with duplicate same-day submissions blocked by `1010`, and view sorted history (`uas704`), so that my 7-day disease activity chart updates accurately.
11. As a `Patient` with an active `CAP` or `MAN` record, I want to open the Lesion tab (even when the app sends the default `"mr-active-001"` alias) and manage 3-tier `Lesion Episode` → `Lesion Location` → `Lesion Photo` records (`lesion01..06`, `loc01..05`, `lphoto01..04`) with JSON `context_tags`, `description`, NRS scores, and AI `annotated_url`, while receiving `9994` if I have no active record and `1010` if the record is already closed.
12. As an assigned `Doctor`, I want to create a `Prescription` (`rx01`) using free-text `medicine_name`, `dosage`, `frequency`, `duration`, and `instruction` with only `medical_record_id`, and allow both `Doctor` and `Patient` to read prescriptions via `GET /api/v1/prescriptions/medical-record/{id}`, so that medication orders work without manual `Medical Visit` or drug-catalog IDs.
13. As an assigned `Doctor`, I want to order free-form `Lab Request` items (`lab01`), enter item results (`PUT /api/v1/lab-requests/items/{id}/result`), and let both `Doctor` and `Patient` fetch requests and results (`lab02`), independent of the rigid `Clinical Test Result` table.
14. As a `Patient` or `Doctor`, I want to register my FCM `Device Token` (`token01`), browse paginated `Notification` items (`notif01`), mark items as read (`notif02`), delete items (`notif04`), and automatically receive a `lab_result` notification (`reference_id = "patient_lab:<record_id>"`) when a lab item result is recorded, so that deep-linking opens the exact `Medical Record` lab screen.

---

## Implementation Decisions

### 1. Sơ đồ Thực thể Liên kết (ERD) Tầng Cầu nối

```mermaid
erDiagram
  FORM_TEMPLATES ||--o{ FORM_SECTIONS : contains
  FORM_SECTIONS ||--o{ FORM_QUESTIONS : contains
  FORM_QUESTIONS ||--o{ FORM_QUESTION_OPTIONS : has
  FORM_QUESTIONS ||--o{ FORM_QUESTIONS : parent_of
  FORM_TEMPLATES ||--o{ CLASSIFY_QUESTIONS : default_for
  CLASSIFY_QUESTIONS ||--o{ CLASSIFY_QUESTION_OPTIONS : has
  FORM_TEMPLATES ||--o{ CLASSIFY_QUESTION_OPTIONS : target_of

  BENHNHAN ||--o{ HOSOBENHAN : owns
  NHANVIEN ||--o{ HOSOBENHAN : assigned_to
  FORM_TEMPLATES ||--o{ HOSOBENHAN : structures

  HOSOBENHAN ||--o| BENHANMAYDAYCAP : "2-way DEFERRABLE (CAP)"
  HOSOBENHAN ||--o| BENHANMAYDAYMAN : "2-way DEFERRABLE (MAN)"
  HOSOBENHAN ||--o{ PHIENKHAM : has_visits
  PHIENKHAM ||--o| PHIENKHAMCAP : "2-way DEFERRABLE (CAP)"
  PHIENKHAM ||--o| PHIENKHAMMAN : "2-way DEFERRABLE (MAN)"

  HOSOBENHAN ||--o{ MEDICAL_RECORD_ANSWERS : stores
  HOSOBENHAN |o--o{ ANSWER_IMAGES : links
  TEPDINHKEM ||--o{ ANSWER_IMAGES : backs

  BENHANMAYDAYMAN ||--o{ NHATKYUASHANGNGAY : tracks_uas7
  HOSOBENHAN ||--o{ DOTTONTHUONGDA : tracks_lesions
  DOTTONTHUONGDA ||--o{ VITRITONTHUONG : locates
  VITRITONTHUONG ||--o{ ANHCHUPTONTHUONG : captures

  PHIENKHAM ||--o{ DONTHUOC : binds_rx
  DONTHUOC ||--o{ CHITIETDONTHUOC : contains_items
  HOSOBENHAN ||--o{ LAB_REQUESTS : orders_labs
  LAB_REQUESTS ||--o{ LAB_REQUEST_ITEMS : contains_tests
  TAIKHOAN ||--o{ DEVICE_TOKENS : registers
  TAIKHOAN ||--o{ NOTIFICATIONS : receives
```

### 2. Quy ước Định danh & Phân quyền Xuyên Module

| Trường trên JSON Slide | Thực thể / Cột DB gốc | Chiều Xuất (Backend → Mobile) | Chiều Nhận (Mobile → Backend) |
| :--- | :--- | :--- | :--- |
| `patient_id` | `benhnhan.ma_benh_nhan` (`= nguoi.ma_nguoi`) | `String.valueOf(ma_benh_nhan)` | Nếu là số: ưu tiên khớp `benhnhan.ma_benh_nhan`, fallback tra `taikhoan.ma_tai_khoan -> ma_nguoi`. Trên `GET /api/v1/medical-records`, nếu không phải số (hoặc tìm kiếm từ khóa): lọc thêm `LOWER(nguoi.ho_ten) LIKE LOWER('%' || q || '%')`. |
| `assigned_doctor_id` | Lưu FK: `hosobenhan.ma_bac_si_phu_trach` (`-> nhanvien.ma_nhan_vien`) | Tra `taikhoan` của `ma_bac_si_phu_trach` → trả **`String.valueOf(ma_tai_khoan)`** (fallback `String.valueOf(ma_nhan_vien)` nếu nhân viên seed không có `taikhoan`). | Ưu tiên tra `taikhoan.ma_tai_khoan -> ma_nguoi` (`ma_nhan_vien`); nếu không khớp mới coi giá trị số đó là `ma_nhan_vien`. |
| Người dùng hiện tại (`PATIENT`) | `SecurityUtils.getCurrentPersonId()` | Khớp `hosobenhan.ma_benh_nhan` | Mọi kiểm tra sở hữu dữ liệu bệnh nhân (`MedicalRecord`, `UAS7`, `Lesion`, `Prescription`, `LabRequest`, `LabResult`) **bắt buộc dùng `getCurrentPersonId()`**, không dùng `getCurrentUserId()` (trừ `answer_images.ma_tai_khoan`, `tepdinhkem.ma_tai_khoan`, `device_tokens`, `notifications` vốn gắn trực tiếp với `taikhoan`). |
| Người dùng hiện tại (`DOCTOR`) | `SecurityUtils.getCurrentPersonId()` (`= ma_nhan_vien`) | Khi gán/so sánh bác sĩ phụ trách trong DB: so `hosobenhan.ma_bac_si_phu_trach` với `SecurityUtils.getCurrentPersonId()` | Nếu hồ sơ chưa được `claim` (`ma_bac_si_phu_trach IS NULL`) hoặc thuộc bác sĩ khác khi gọi `PUT /answers` (bởi `DOCTOR`), `POST /close`, `POST /lab-requests`, `PUT /lab-requests/items/{id}/result`, `POST /prescriptions` (luồng Slide) → ném `SLIDE_FORBIDDEN` (`"1009"`, HTTP `403`). |

### 3. Quy tắc Cầu nối Trạng thái & Khóa Ngoại 2 Chiều (`Subtype/Visit Bridge`)

1. **Khởi tạo Hồ sơ (`POST /api/v1/medical-records` — `medrec03`)**:
   - Xác định `patientId`: nếu caller là `PATIENT`/`BENH_NHAN` → lấy `SecurityUtils.getCurrentPersonId()`; nếu caller là `DOCTOR`/`ADMIN` và gửi `patient_id` → giải tham chiếu sang `ma_benh_nhan`.
   - Kiểm tra `form_templates` theo `template_id` (không tồn tại hoặc `dang_hoat_dong = FALSE` → ném `SLIDE_NOT_FOUND` `"9994"`, HTTP `404`).
   - Kiểm tra bệnh nhân đã có `Active Medical Record` (`trang_thai NOT IN ('completed', 'cancelled')`) chưa → nếu đã có, ném `SLIDE_CONFLICT` (`"1010"`, HTTP `409`).
   - Lưu `hosobenhan` với `loai_benh_an = template.loai_benh_an`, `trang_thai = status` (`'pending'` mặc định hoặc `'draft'`), `template_id = template.template_id`.
   - **Cầu nối Subtype bắt buộc trong cùng `@Transactional`**:
     - Nếu `loai_benh_an = 'CAP'` → `saveAndFlush` một bản ghi `AcuteUrticariaRecord` (`ma_ho_so = record.ma_ho_so`).
     - Nếu `loai_benh_an = 'MAN'` → `saveAndFlush` một bản ghi `ChronicUrticariaRecord` (`ma_ho_so = record.ma_ho_so`).
   - Lưu danh sách `answers[]` vào `medical_record_answers` + đồng bộ mềm best-effort (`q-onset-date` / `q-acute-onset-date` → `thoi_gian_khoi_phat_tuan` tính theo `(CURRENT_DATE - onsetDate) / 7.0` nếu `onsetDate <= CURRENT_DATE`; `q-doctor-diagnosis` / `q-acute-doctor-diagnosis` → `chan_doan_ban_dau_phong_kham`).
   - **Quy thuộc `answer_images` nháp**: Tìm mọi dòng `answer_images` có `ma_tai_khoan = getCurrentUserId()` và `ma_ho_so IS NULL`:
     - Nếu `question_id` nằm trong tập `answers[].question_id` vừa nộp → cập nhật `answer_images.ma_ho_so = record.ma_ho_so` và cập nhật `tepdinhkem.ma_ho_so = record.ma_ho_so` (nếu đang `NULL`).
     - Nếu `question_id` không nằm trong tập `answers[]` vừa nộp → xóa dòng nháp khỏi `answer_images` (giữ nguyên `tepdinhkem`).

2. **Tiếp nhận Ca khám (`POST /api/v1/medical-records/{id}/claim` — `medrec07`)**:
   - Chỉ cho phép `DOCTOR`/`BAC_SI`/`ADMIN` (có hồ sơ `nhanvien` tương ứng `getCurrentPersonId()`).
   - Truy vấn `hosobenhan` với khóa ghi (`PESSIMISTIC_WRITE`); không tìm thấy → `"9994"` (`404`).
   - Nếu `trang_thai != 'pending'` → ném `"1010"` (`409`).
   - Cập nhật `trang_thai = 'in_progress'`, `ma_bac_si_phu_trach = doctorPersonId`, `thoi_diem_kham_lan_dau = COALESCE(thoi_diem_kham_lan_dau, OffsetDateTime.now())`.
   - **Cầu nối Phiên khám bắt buộc (`ensurePrimaryVisitBridge`) trong cùng `@Transactional`**:
     - Nếu `phienkham` của `ma_ho_so` chưa tồn tại: chèn `MedicalVisit` (`ma_ho_so`, `ma_bac_si = doctorPersonId`, `loai_benh_an = record.loai_benh_an`, `ngay_kham = LocalDate.now()`, `lan_kham_thu = 1`) rồi chèn ngay dòng con `AcuteVisit` (`phienkhamcap`) nếu `'CAP'` hoặc `ChronicVisit` (`phienkhamman`) nếu `'MAN'`.

3. **Cập nhật Câu trả lời (`PUT /api/v1/medical-records/{id}/answers` — `medrec10`) & Đóng ca (`POST /api/v1/medical-records/{id}/close` — `medrec11`)**:
   - Nếu `trang_thai IN ('completed', 'cancelled')` → ném `"1010"` (`409`) cho cả `PATIENT` lẫn `DOCTOR`.
   - Với `PUT /answers`:
     - Nếu caller là `PATIENT`: phải đúng chủ hồ sơ (`record.ma_benh_nhan == getCurrentPersonId()`, sai → `"1009"` `403`) và chỉ được cập nhật câu hỏi thuộc section `filled_by IN ('patient', 'patdoc')` (cố ghi section `'doctor'` → `"1009"` `403`).
     - Nếu caller là `DOCTOR`: nếu `ma_bac_si_phu_trach != null && ma_bac_si_phu_trach != getCurrentPersonId()` → ném `"1009"` (`403`). Upsert theo khóa `(ma_ho_so, question_id)`.
   - Với `POST /close`:
     - Chỉ `DOCTOR` phụ trách (`ma_bac_si_phu_trach != null && ma_bac_si_phu_trach == getCurrentPersonId()`, sai → `"1009"` `403`).
     - Nhận `status IN ('completed', 'cancelled')` (khác → `"2003"` `400`), `instructions` (nullable): cập nhật `hosobenhan.trang_thai`, `hosobenhan.dan_do`, `hosobenhan.thoi_diem_hoan_tat = OffsetDateTime.now()`, đồng thời nếu có `phienkham` thì cập nhật `phienkham.dan_do = instructions` trên phiên khám mới nhất.

### 4. Hợp đồng Endpoint Chuẩn Slide theo Cụm Module

#### 4.1. Cụm Template & Answer Images (Wave 2 — Task `04`)
- `GET /api/v1/templates` (`tmpl02`): trả danh sách `Template[]` (mặc định lọc `dang_hoat_dong = TRUE`, kèm cây 4 tầng `sections -> questions -> options` sắp xếp theo `thu_tu`).
- `GET /api/v1/templates/{id}` (`tmpl03`): trả `Template` 4 tầng; không thấy → `"9994"` (`404`).
- `GET /api/v1/templates/{id}/sections` (`sec01`): trả `TemplateSection[]` (kèm `questions -> options`); không thấy template → `"9994"` (`404`).
- `GET /api/v1/sections/{id}/questions` (`ques01`): trả `TemplateQuestion[]` (kèm `options`); không thấy section → `"9994"` (`404`).
- `POST /api/v1/answer-images` (`ansimg01`): nhận `{ medical_record_id?, question_id, option_value?, attachment_id }`. Kiểm tra tồn tại `question_id` và `attachment_id` (`"9994"`), kiểm tra quyền sở hữu hồ sơ/ảnh (`"1009"`), kiểm tra hồ sơ chưa kết thúc (`"1010"`), kiểm tra số lượng ảnh hiện gắn với câu hỏi không vượt `so_anh_toi_da` (`"1008"` HTTP `400`). Trả `201 Created` (`code = "1001"`) `AnswerImageLink` (`{ id, medical_record_id?, question_id, option_value, attachment_id, attachment: { id, file_url, ... }, created_at }`).
- `GET /api/v1/answer-images` (`ansimg03`): lọc theo `medical_record_id` (tùy chọn) và `question_id` (tùy chọn); nếu không truyền `medical_record_id`, trả các liên kết nháp `ma_ho_so IS NULL` của `getCurrentUserId()`.
- `DELETE /api/v1/answer-images/{id}` (`ansimg04`): chỉ xóa bản ghi trong `answer_images`, giữ nguyên `tepdinhkem`.

#### 4.2. Cụm Medical Record & Doctor Case Bridge (Wave 3 — Task `06`)
- `GET /api/v1/medical-records/classify-questions` (`medrec01`): trả mảng `ClassifyQuestion[]` đang hoạt động kèm `options[]`.
- `POST /api/v1/medical-records/classify` (`medrec02`): nhận `{ answers: [{ question_id, option_id?, option_value? }] }`, chọn phương án khớp có `uu_tien_phan_loai` cao nhất → trả `{ template_id, template_name, reason }`.
- `POST /api/v1/medical-records` (`medrec03`): nhận `{ template_id, status?, answers[], patient_id? }` → trả `201 Created` `MedicalRecordDetail`.
- `GET /api/v1/medical-records/my-records` (`medrec13` — `PATIENT`): nhận `status`, `page` (mặc định `1`), `limit` (mặc định `20`) → trả `PaginatedResponse<MedicalRecordSummary>` (`{ items, page, limit, total_records, total_pages }`).
- `GET /api/v1/medical-records` (`medrec04` / `medrec13` — `DOCTOR`, `ADMIN`): nhận `status`, `patient_id`, `assigned_doctor_id`, `page` (mặc định `1`), `limit` (mặc định `10`, fallback đọc `size` nếu thiếu `limit`) → trả `PaginatedResponse<MedicalRecordSummary>`.
- `GET /api/v1/medical-records/{id}/summary` (`medrec06`): trả `MedicalRecordSummary` (kiểm tra quyền xem cho `PATIENT` sở hữu hoặc `DOCTOR`/`ADMIN`).
- `GET /api/v1/medical-records/{id}` (`medrec05`/`medrec08`): trả `MedicalRecordDetail` (`MedicalRecordSummary` + `template` 4 tầng + `answers[]` kèm `attachments[]` từ `answer_images`). Với hồ sơ cũ `template_id IS NULL`, suy diễn `template_id` theo `loai_benh_an`.
- `PUT /api/v1/medical-records/{id}/answers` (`medrec10`), `POST /api/v1/medical-records/{id}/claim` (`medrec07`), `POST /api/v1/medical-records/{id}/close` (`medrec11`): theo đúng mục 3 ở trên.
- Cập nhật `SecurityConfig` & `GlobalExceptionHandler`: trả `SLIDE_FORBIDDEN` (`"1009"`, HTTP `403`) cho `AccessDeniedException`.

#### 4.3. Cụm UAS7 Slide Compat (Wave 3 — Task `07`)
- Giữ nguyên toàn bộ `/api/v1/uas7-scores*` và `/api/v1/uas7-cycles*` để bảo toàn `Uas7ControllerTest`.
- Mở mới 3 route chuẩn Slide trên `/api/v1/uas7/*`:
  - `GET /api/v1/uas7/eligibility` (`uas701`): luôn trả `200 OK` `{ eligible: boolean, medical_record_id: string | null, reason: string | null }` (chỉ `eligible = true` khi bệnh nhân có hồ sơ active loại `'MAN'`).
  - `POST /api/v1/uas7/scores` (`uas702`): nhận `{ medical_record_id, score_date, hss7, iss7, note? }`. Nếu hồ sơ không tồn tại / không active / không phải `'MAN'` → `"9994"` (`404`) hoặc `"1010"` (`409` nếu đã đóng); nếu trùng `(ma_benh_nhan, score_date)` → `"1010"` (`409`). Lưu `ghi_chu = note`, nếu bệnh nhân đang có chu kỳ `DANG_THEO_DOI` bao phủ `score_date` thì tự gắn `ma_chu_ky` + `ngay_thu_may_trong_chu_ky`, ngược lại để `NULL`. Trả `201 Created` `Uas7HistoryEntry`.
  - `GET /api/v1/uas7/history` (`uas704`): nhận `medical_record_id?`, `patient_id?`, `from_date?`, `to_date?` → trả mảng `Uas7HistoryEntry[]` sắp xếp tăng dần theo `score_date`.

#### 4.4. Cụm Lesion 3 Tầng (Wave 4 — Task `08`)
- Giữ nguyên `/api/v1/lesion-episodes*` để bảo toàn `LesionEpisodeControllerTest`.
- Mở mới 3 tầng chuẩn Slide:
  - **Tầng 1 (`/api/v1/lesions`)**: `GET` (phân trang `{ items, page, limit, total_records, total_pages }`), `POST`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`. Giải tham chiếu `medical_record_id = "mr-active-001"` (hoặc rỗng với `PATIENT`) sang hồ sơ active hiện tại (`CAP` hoặc `MAN`); chưa có hồ sơ active → `"9994"` (`404`); ghi/sửa/xóa trên hồ sơ đã `completed`/`cancelled` → `"1010"` (`409`). `context_tags` nhận cả chuỗi JSON hoặc mảng chuỗi, trả ra mảng `string[]` (hoặc chuỗi JSON tương thích `parseContextTags`).
  - **Tầng 2 (`/api/v1/lesion-locations`)**: `GET /episode/{episode_id}`, `POST`, `PUT /{id}`, `DELETE /{id}` (ánh xạ `body_part` ↔ `vi_tri_co_the`, `description` ↔ `mo_ta`, `medication_taken_ago` ↔ `thoi_gian_dung_thuoc_truoc_khi_xuat_hien`, `medication_unit` `'hour'|'day'` ↔ `don_vi_thoi_gian`).
  - **Tầng 3 (`/api/v1/lesion-photos`)**: `GET /location/{location_id}` (`lphoto02` theo ADR-0002, kèm object `attachment: { id, file_url }`), `POST`, `PUT /{id}`, `DELETE /{id}` (kiểm tra `milestone IN ('start','peak','normal')`, điểm NRS `0..10`, lưu `annotated_url` ↔ `url_anh_phan_tich`).

#### 4.5. Cụm Prescription Slide Adapter & Lab Request (Wave 4 — Task `09` & `10`)
- **Task `09` (`Prescription`)**:
  - Sửa lỗi kiểm tra quyền bệnh nhân trong `PrescriptionServiceImpl` sang `SecurityUtils.getCurrentPersonId()`.
  - Mở rộng `POST /api/v1/prescriptions`: nếu body mang trường `medical_record_id` (luồng Slide `rx01`), kiểm tra bác sĩ hiện tại là `assigned_doctor_id` của hồ sơ (`"1009"` nếu sai, `"1010"` nếu hồ sơ đã đóng), tự lấy/khởi tạo `phienkham` cầu nối mới nhất của hồ sơ, lưu `note` → `ghi_chu_dieu_tri`, và với từng thuốc lưu `medicine_name` → `ten_thuoc_bo_sung` (`ma_thuoc = NULL`), `dosage` → `lieu_dung`, `frequency` → `tan_suat_dung`, `duration` → `thoi_gian_dung`, `instruction` → `huong_dan_su_dung`, trả `201 Created` theo schema `PrescriptionRecord` (`id`, `medical_record_id`, `note`, `created_at`, `items[]`). Nếu body mang `record_id` + `phien_kham_id` (luồng cũ), giữ nguyên 100% hành vi và response cũ.
  - Mở mới `GET /api/v1/prescriptions/medical-record/{medical_record_id}` trả `PrescriptionRecord[]` cho `PATIENT` sở hữu hoặc `DOCTOR`/`ADMIN`.
- **Task `10` (`LabRequest`)**:
  - Sửa lỗi kiểm tra quyền bệnh nhân trong `LabResultServiceImpl` sang `SecurityUtils.getCurrentPersonId()`.
  - Xây mới package `features/labrequest`:
    - `POST /api/v1/lab-requests` (`lab01`): kiểm tra đúng bác sĩ phụ trách (`"1009"`) và hồ sơ chưa đóng (`"1010"`), tạo `lab_requests` + `lab_request_items`, trả `201 Created` `LabRequestRecord`.
    - `GET /api/v1/lab-requests/medical-record/{medical_record_id}` (`lab02`): trả `LabRequestRecord[]` kèm `items[]` (`result_id` sinh dạng `'lab-res-' + itemId` khi `gia_tri_ket_qua != null`, ngược lại `null`).
    - `PUT /api/v1/lab-requests/items/{lab_request_item_id}/result`: kiểm tra đúng bác sĩ phụ trách (`"1009"`) và hồ sơ chưa đóng (`"1010"`), lưu `result_value`, `result_note`, `thoi_diem_co_ket_qua = OffsetDateTime.now()`, trả `LabRequestItemResult` (đồng thời lộ seam sự kiện/service nội bộ để Task `11` ở Wave 5 gắn trigger thông báo).

#### 4.6. Cụm Notifications & Device Tokens (Wave 5 — Task `11`)
- `POST /api/v1/device-tokens` (`token01`): upsert `(ma_tai_khoan, fcm_token)` với `device_type IN ('android', 'ios')`, trả `{ fcm_token, device_type }`.
- `GET /api/v1/notifications` (`notif01`): phân trang `{ items, page, limit, total_records, total_pages }` của `getCurrentUserId()` sắp xếp mới nhất trước.
- `PUT /api/v1/notifications/{id}/read` (`notif02`): kiểm tra thuộc `getCurrentUserId()` (`"9994"` hoặc `"1009"`), đặt `da_doc = TRUE`, trả `NotificationItem`.
- `DELETE /api/v1/notifications/{id}` (`notif04`): xóa thông báo của `getCurrentUserId()`.
- **Trigger kết quả xét nghiệm**: Khi `updateLabResult` cập nhật kết quả cho một `lab_request_items`, nếu bệnh nhân chủ hồ sơ có `taikhoan`, tự động tạo bản ghi `notifications` với `loai_thong_bao = 'lab_result'`, `reference_id = 'patient_lab:' + ma_ho_so`, và gửi đẩy qua port `PushNotificationSender` (no-op log mặc định khi chưa cấu hình khóa FCM thật để môi trường dev/test không phụ thuộc mạng ngoài).

---

## Testing Decisions

### 1. Nguyên tắc & Seam Kiểm thử Chuẩn
- **Chỉ kiểm thử hành vi quan sát được qua biên ngoài (External Seam)**:
  1. **HTTP Controller Seam (`@WebMvcTest` + `MockMvc` + Spring Security Filter)**: Seam chính để xác nhận đường dẫn URL, HTTP status, phân quyền `@PreAuthorize` (`403 -> "1009"`), cấu trúc JSON envelope `{ code, message, data }` và tên trường snake_case khớp tuyệt đối với Zod schema của Mobile.
  2. **Service Domain Seam (`@ExtendWith(MockitoExtension.class)`)**: Kiểm thử bất biến nghiệp vụ, cầu nối tự động `CAP`/`MAN` + `phienkham` + `phienkhamcap`/`phienkhamman`, quy thuộc `answer_images` 2 pha, giải tham chiếu `"mr-active-001"`, ánh xạ 2 chiều `assigned_doctor_id` (`ma_tai_khoan` ↔ `ma_nhan_vien`) và các mã lỗi `1008`/`1009`/`1010`/`9994`.
- **Prior Art trong Codebase**: Bám sát mẫu thiết kế của `PatientMedicalRecordControllerTest`, `ExamServiceImplTest`, `Uas7ControllerTest`, `LesionEpisodeControllerTest`, `PrescriptionControllerTest` và `GlobalExceptionHandlerTest`.
- **Hồi quy Bắt buộc**: Sau mỗi ticket, toàn bộ 514+ test cũ và mới phải xanh 100% qua `.\mvnw.cmd test`.

---

## Out of Scope

- Chỉnh sửa bất kỳ file nguồn hay test nào bên trong repo `DrMayDayMobile`.
- Triển khai API `user_notification_settings` (Mobile hiện chỉ lưu cục bộ trên MMKV và không phát sinh gọi mạng).
- Triển khai dịch vụ suy luận ảnh AI Predict (chạy độc lập tại cổng `:8000` ngoài `DrMayDayBackend`).
- Ánh xạ tự động toàn bộ câu hỏi biểu mẫu động tùy ý sang 10+ bảng lâm sàng chuyên sâu ngoài 3 trường cầu nối cốt lõi (`thoi_gian_khoi_phat_tuan`, `chan_doan_ban_dau_phong_kham`, `dan_do`).

## Further Notes

- Thứ tự tích hợp DDL: Mục `02` (Wave 1) cập nhật `tepdinhkem.ma_ho_so` nullable → Mục `04` (Wave 2) tích hợp trọn vẹn `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` vào `sql/init.sql` và `DatabaseSeeder.java` → Các mục `06..11` (Wave 3–5) chỉ đọc `sql/init.sql`.
