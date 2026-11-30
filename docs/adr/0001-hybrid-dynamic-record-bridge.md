# 0001. Kiến trúc Cầu nối Lai Biểu mẫu động + Subtype/Phiên khám (`Hybrid Dynamic Form + Subtype/Visit Bridge`) và Gói DDL Tổng hợp

- **Status**: accepted

Để tắt tuần tự toàn bộ các cờ `USE_MOCK` trên `DrMayDayMobile` mà **không sửa bất kỳ dòng code nào phía Mobile** và **không phá vỡ 514 unit/controller test hiện hữu trên `DrMayDayBackend`**, hệ thống áp dụng kiến trúc **Hybrid Dynamic Form + Subtype/Visit Bridge**: bổ sung lớp bảng biểu mẫu động 4 tầng (`form_templates` → `form_sections` → `form_questions` → `form_question_options`), bảng phân loại (`classify_questions*`), bảng câu trả lời (`medical_record_answers`) và liên kết ảnh 2 pha (`answer_images`) gắn trực tiếp trên siêu thực thể `hosobenhan`, đồng thời tự động sinh các dòng cầu nối bắt buộc ở `benhanmaydaycap`/`benhanmaydayman` (khi tạo hồ sơ) và `phienkham` + `phienkhamcap`/`phienkhamman` (khi Bác sĩ `claim` ca khám hoặc kê đơn) để thỏa mãn toàn bộ khóa ngoại `DEFERRABLE INITIALLY DEFERRED` của PostgreSQL 16. Toàn bộ thay đổi schema của Wave 2–5 được đóng gói thành một bản DDL duy nhất (`docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql`) áp vào `sql/init.sql` một lần ở Wave 2 nhằm triệt tiêu xung đột nhánh song song ở Wave 3–5.

```mermaid
flowchart TB
  subgraph Mobile["DrMayDayMobile (Không sửa code - Hợp đồng Slide APIs + Zod)"]
    M_TMPL["Template 4-tier & Answer Images"]
    M_REC["Medical Record & Doctor Case (medrec01..13)"]
    M_TRACK["UAS7 (uas701..04) & Lesion 3-tier (mr-active-001)"]
    M_CLIN["Lab Request (lab01/02) & Prescription (rx01) & FCM"]
  end

  subgraph Bridge["Tầng Cầu nối Hybrid (Wave 2–5)"]
    DYN["form_templates / sections / questions / options\nmedical_record_answers + answer_images (ma_ho_so NULL -> claim)"]
    HSBA["hosobenhan mở rộng\n(template_id, ma_bac_si_phu_trach, dan_do, timestamps)"]
    LAB_NEW["lab_requests + lab_request_items\ndevice_tokens + notifications"]
  end

  subgraph LegacyDB["Lõi Lâm sàng Cột cứng (sql/init.sql - Bảo toàn 100% API & Test cũ)"]
    SUB_REC["benhanmaydaycap (CAP) / benhanmaydayman (MAN)\n[2-way DEFERRABLE FK]"]
    VISIT["phienkham + phienkhamcap / phienkhamman\n[2-way DEFERRABLE FK]"]
    UAS_LES["nhatkyuashangngay (MAN) / dottonthuongda (CAP & MAN)"]
    RX_KQCLS["donthuoc + chitietdonthuoc / ketquacanlamsang*"]
  end

  M_TMPL --> DYN
  M_REC --> HSBA
  DYN --> HSBA
  HSBA -- "Tự sinh khi POST /medical-records" --> SUB_REC
  HSBA -- "Tự sinh khi POST /claim hoặc kê đơn" --> VISIT
  M_TRACK --> UAS_LES
  UAS_LES --> HSBA
  UAS_LES --> SUB_REC
  M_CLIN --> LAB_NEW
  M_CLIN --> RX_KQCLS
  LAB_NEW --> HSBA
  RX_KQCLS --> VISIT
```

## Considered Options

- **Phương án A — Bỏ các khóa ngoại `DEFERRABLE` và viết lại toàn bộ mô hình lâm sàng sang JSON động thuần túy**: Đơn giản hóa luồng Mobile nhưng phá hủy tính toàn vẹn dữ liệu nghiên cứu lâm sàng trong `sql/init.sql` và làm gãy hàng loạt controller/service/test chuyên khoa đã hoàn thiện (`/api/v1/patients/{id}/medical-records`, `/api/v1/exams`, `/api/v1/lab-results`, `/api/v1/uas7-scores`, `/api/v1/lesion-episodes`).
- **Phương án B — Ép ánh xạ cứng 1:1 từng câu hỏi Dynamic Form vào 12+ bảng chuyên khoa ngay lúc lưu**: Dễ nổ lỗi `CHECK` constraint biconditional phức tạp trong `sql/init.sql` (ví dụ `ck_hoso_giadinh_detail`, `ck_detail_tien_su_*`) mỗi khi quản trị viên thêm/sửa câu hỏi hoặc khi bệnh nhân lưu nháp (`draft`).
- **Phương án C — Hybrid Dynamic Form + Subtype/Visit Bridge (Được chọn)**: Tách riêng lớp lưu trữ câu trả lời động để phục vụ 100% hợp đồng Mobile, chỉ khởi tạo dòng cầu nối tối thiểu hợp lệ sang `benhanmaydaycap`/`benhanmaydayman` và `phienkham` + `phienkhamcap`/`phienkhamman`, kèm đồng bộ mềm (best-effort, không chặn giao dịch) cho 3 trường cốt lõi (`q-onset-date`, `q-doctor-diagnosis`, `instructions`).

## Quyết định Chi tiết trên 4 Trục Kiến trúc & Hệ quả Liên Module

### 1. Lưu trữ Biểu mẫu động 4 tầng, Phân loại & Liên kết ảnh 2 pha (`answer_images`)

- **Định danh bảng cấu hình vs. bảng giao dịch**: 6 bảng cấu hình (`form_templates`, `form_sections`, `form_questions`, `form_question_options`, `classify_questions`, `classify_question_options`) dùng khóa chính `VARCHAR(100)` để khớp trực tiếp với slug chuẩn của Mobile (`'tmpl-urticaria-v1'`, `'tmpl-urticaria-acute-v1'`, `'cq-1'`, `'cq-2'`). 2 bảng dữ liệu phát sinh (`medical_record_answers` có `UNIQUE (ma_ho_so, question_id)` và `answer_images`) dùng `BIGINT GENERATED ALWAYS AS IDENTITY`.
- **Quy thuộc ảnh câu trả lời 2 pha (`ansimg01` → `medrec03`)**: Trên Mobile (`QuestionItem.tsx`), người dùng chọn ảnh và gọi `POST /api/v1/answer-images` ngay khi `medical_record_id` còn `undefined`, sau đó lúc nộp `POST /api/v1/medical-records` chỉ gửi mảng `answers[]` không kèm `attachments`. Do đó:
  - `answer_images.ma_ho_so` được phép `NULL`, bắt buộc ghi nhận `ma_tai_khoan NOT NULL` (tài khoản gắn ảnh) và `ma_tep_dinh_kem NOT NULL`.
  - Giới hạn `max_images` (mã lỗi `"1008"` khi vượt trần) được đếm theo `(ma_ho_so, question_id)` nếu đã có hồ sơ, hoặc theo `(ma_tai_khoan, question_id) WHERE ma_ho_so IS NULL` nếu đang soạn hồ sơ mới.
  - Khi thực thi `POST /api/v1/medical-records`, hệ thống tự động gắn `ma_ho_so` vừa tạo (trên cả `answer_images.ma_ho_so` và `tepdinhkem.ma_ho_so`) cho các liên kết nháp `ma_ho_so IS NULL` của `ma_tai_khoan` đó có `question_id` thuộc danh sách câu trả lời hợp lệ vừa nộp; các liên kết nháp bị loại bỏ (do strip câu hỏi ẩn hoặc phiên nháp cũ bỏ dở) được xóa khỏi `answer_images` nhưng giữ nguyên tệp vật lý trong `tepdinhkem` đúng ngữ nghĩa `ansimg04`.

### 2. Cầu nối tự động Subtype (`CAP`/`MAN`), Phiên khám (`phienkham`) & Điều kiện mở khóa `UAS7`/`Lesion`

- **Phân loại mẫu biểu mẫu & Cầu nối Subtype hồ sơ**: Bảng `form_templates` có cột `loai_benh_an TEXT NOT NULL CHECK (loai_benh_an IN ('CAP', 'MAN'))`. Hệ thống seed sẵn 2 mẫu đang hoạt động:
  - `'tmpl-urticaria-v1'` (*Phiếu khám Mề đay mạn tính*, `loai_benh_an = 'MAN'`) — giữ đúng ID mặc định của Mobile, khớp nhánh phân loại `chronic_gte_6w` (`>= 6 tuần`).
  - `'tmpl-urticaria-acute-v1'` (*Phiếu khám Mề đay cấp tính*, `loai_benh_an = 'CAP'`) — khớp nhánh phân loại `acute_lt_6w` (`< 6 tuần`).
  Khi `POST /api/v1/medical-records` tạo dòng `hosobenhan`, hệ thống lấy `loai_benh_an` từ `form_templates` và khởi tạo ngay dòng cầu nối tương ứng trong `benhanmaydaycap` hoặc `benhanmaydayman` trong cùng `@Transactional`.
- **Cầu nối Phiên khám khi `claim` hoặc kê đơn**: Khi Bác sĩ gọi `POST /api/v1/medical-records/{id}/claim` (`medrec07`), hệ thống khóa dòng `hosobenhan` chống tranh chấp; nếu `status != 'pending'` ném mã `"1010"` (`HTTP 409`). Khi chuyển sang `'in_progress'` và gán `ma_bac_si_phu_trach = ma_nhan_vien`, hệ thống tự động đảm bảo tồn tại `phienkham` (`lan_kham_thu = 1`, `ngay_kham = CURRENT_DATE`) **cùng dòng cầu nối `phienkhamcap` hoặc `phienkhamman`** trong cùng transaction (đồng thời áp dụng helper khởi tạo subtype này cho cả `ExamServiceImpl.createExam`).
- **Đồng bộ chiều ngược tối giản (Best-effort)**:
  - Khi đóng ca `POST /api/v1/medical-records/{id}/close` (`completed` | `cancelled`), trường `instructions` được ghi vào `hosobenhan.dan_do` và đồng bộ sang `phienkham.dan_do` của phiên khám mới nhất, kèm cập nhật `hosobenhan.thoi_diem_hoan_tat`.
  - Khi lưu `answers[]`, chỉ đồng bộ mềm (nếu parse hợp lệ, không bao giờ ném lỗi chặn lưu) cho `q-onset-date` → `hosobenhan.thoi_gian_khoi_phat_tuan` và `q-doctor-diagnosis` → `hosobenhan.chan_doan_ban_dau_phong_kham`.
- **Tư cách `UAS7` vs. `Lesion` và giải tham chiếu `"mr-active-001"`**:
  - `GET /api/v1/uas7/eligibility` (`uas701`) luôn trả `HTTP 200`: `eligible = true` kèm `medical_record_id` chỉ khi bệnh nhân có hồ sơ active (`status NOT IN ('completed', 'cancelled')`) thuộc loại `'MAN'`; ngược lại trả `{ eligible: false, medical_record_id: null, reason: "..." }`.
  - Cụm `/api/v1/lesions*` hỗ trợ **cả hồ sơ `'CAP'` và `'MAN'`** thông qua cột mới `dottonthuongda.ma_ho_so` tham chiếu `hosobenhan (ma_ho_so, ma_benh_nhan)` (tự điền thêm `ma_ho_so_man = ma_ho_so` khi là `'MAN'`), tháo bỏ 2 ràng buộc biconditional `ck_dottonthuongda_hoancanh` và `ck_vitritonthuong_hoancanh` để chứa chuỗi JSON `context_tags`. Đặc biệt, vì `LesionEpisodeListScreen` & `LesionEpisodeFormScreen` trên Mobile gửi cứng `medical_record_id = "mr-active-001"` khi mở từ thanh tab dưới cùng, Backend giải tham chiếu `"mr-active-001"` (hoặc rỗng với `PATIENT`) sang hồ sơ active hiện tại của bệnh nhân (trả `"9994"`/404 nếu chưa có hồ sơ active, `"1010"`/409 nếu ghi vào hồ sơ đã `completed`/`cancelled`).

### 3. Hóa giải đụng độ URL `/api/v1/medical-records*` mà không phá vỡ Test hiện hữu

- Toàn bộ 514 test hiện có không gọi `/api/v1/medical-records` hay `/api/v1/medical-records/{id}` (test hiện hữu `PatientMedicalRecordControllerTest` gọi `/api/v1/patients/{patient_id}/medical-records` và `/history`).
- Do đó, chuyển thẳng `GET /api/v1/medical-records` sang `PaginatedResponse<MedicalRecordSummary>` (`items`, `page` 1-based, `limit` mặc định 10 với fallback đọc `size`, hỗ trợ lọc `status`, `assigned_doctor_id`, và `patient_id` khớp số nguyên theo mã bệnh nhân hoặc khớp chuỗi con theo `nguoi.ho_ten`) và chuyển thẳng `GET /api/v1/medical-records/{id}` sang `MedicalRecordDetail` chuẩn Slide.
- Các bản ghi `hosobenhan` cũ được tạo từ API chuyên khoa có `template_id IS NULL` tự động suy diễn `template_id` mặc định theo `loai_benh_an` (`'tmpl-urticaria-acute-v1'` cho `'CAP'`, `'tmpl-urticaria-v1'` cho `'MAN'`) và trả `answers: []`. Toàn bộ `PatientMedicalRecordController`, `ExamController`, `LabResultController`, `Uas7Controller` (`/api/v1/uas7-scores*`), `LesionEpisodeController` (`/api/v1/lesion-episodes*`) và `PUT/DELETE /api/v1/medical-records/{id}` được giữ nguyên 100%.

### 4. Chuẩn hóa Định danh (`patient_id` vs. `assigned_doctor_id`) và Mã lỗi `403 → 1009` vs. `409 → 1010`

- **Hóa giải lệch `ma_tai_khoan` vs. `ma_nguoi` với Client Guard của Mobile**:
  - `authMapper.ts` trên Mobile gán `session.user.id = String(user_id)` (`= taikhoan.ma_tai_khoan`), và `clinicalRepository.ts` kiểm tra trực tiếp ở client `assignedDoctorId === session.user.id`. Trong khi đó bệnh nhân do Bác sĩ tạo tại quầy (`docpat02`) chỉ có `nguoi.ma_nguoi` (`= benhnhan.ma_benh_nhan`), làm lệch dãy tự tăng giữa `taikhoan` và `nguoi`.
  - Quy ước thống nhất trên toàn bộ API Slide:
    1. **`patient_id` luôn biểu diễn `benhnhan.ma_benh_nhan` (`= nguoi.ma_nguoi`)**; khi nhận tham số `patient_id` kiểu số, ưu tiên tra `benhnhan.ma_benh_nhan`, chỉ fallback tra `taikhoan.ma_tai_khoan -> ma_nguoi` nếu không tìm thấy. Đồng thời sửa lỗi đang so nhầm `getCurrentUserId()` thay vì `getCurrentPersonId()` tại `PrescriptionServiceImpl` và `LabResultServiceImpl`.
    2. **`assigned_doctor_id` lưu khóa ngoại DB tại `hosobenhan.ma_bac_si_phu_trach -> nhanvien(ma_nhan_vien)`, nhưng khi trả JSON Slide luôn xuất `taikhoan.ma_tai_khoan` của bác sĩ đó** (fallback `ma_nhan_vien` nếu dữ liệu seed không có tài khoản); ở chiều nhận query `?assigned_doctor_id=X`, ưu tiên giải tham chiếu `taikhoan.ma_tai_khoan -> ma_nhan_vien` trước khi fallback sang `ma_nhan_vien`.
- **Chuẩn hóa mã lỗi HTTP `403` và `409`**:
  - Cập nhật `SecurityConfig.customAccessDeniedHandler` và `GlobalExceptionHandler.handleAccessDeniedException` đổi từ `ErrorCode.ADMIN_ROLE_REQUIRED` (`"3102"`, bị `errorCodes.ts` của Mobile ánh xạ nhầm sang `'1010'`) sang `ErrorCode.SLIDE_FORBIDDEN` (`"1009"`, `HTTP 403`).
  - Giữ nguyên mã `"3106"` (`CANNOT_ACCESS_ANOTHER_USER_DATA` — Mobile vẫn ánh xạ `403 -> '1009'` khi gặp mã lạ) trên các service cũ đang có unit/controller test khóa cứng `"3106"`; các endpoint Slide mới ném tường minh `"1009"` (`HTTP 403`) khi sai `assigned_doctor_id`/vai trò, `"1010"` (`HTTP 409`) khi xung đột trạng thái (`claim` lại, sửa/đóng hồ sơ đã kết thúc, chấm trùng ngày UAS7), `"1008"` (`HTTP 400`) khi vượt `max_images`, và `"9994"` (`HTTP 404`) khi không tìm thấy bản ghi hoặc chưa có hồ sơ active.

### 5. Tách biệt `LabRequest`, Mở rộng `Prescription` & Trigger Thông báo Deep-Link

- Xây dựng 2 bảng độc lập `lab_requests` và `lab_request_items` gắn `hosobenhan(ma_ho_so)` cho `/api/v1/lab-requests*`, tách biệt hoàn toàn với `ketquacanlamsang*` của `/api/v1/lab-results`.
- Mở rộng `chitietdonthuoc` thêm `tan_suat_dung` (`frequency`) và `huong_dan_su_dung` (`instruction`), lưu tên thuốc tự do của Mobile vào `ten_thuoc_bo_sung` (`ma_thuoc = NULL`, thỏa `ck_ctdt_mot_thuoc`), tự giải tham chiếu `ma_phien_kham` mới nhất từ `ma_ho_so` trên `POST /api/v1/prescriptions` và mở `GET /api/v1/prescriptions/medical-record/{id}`.
- Bổ sung bảng `device_tokens` và `notifications` (`reference_id VARCHAR(150)`): khi Bác sĩ cập nhật kết quả xét nghiệm qua `PUT /api/v1/lab-requests/items/{id}/result`, hệ thống tạo thông báo `type = 'lab_result'` với `reference_id = 'patient_lab:' || ma_ho_so` để khớp chính xác bộ định tuyến `deepLinkRouter.ts` trên Mobile.

## Consequences

- `DrMayDayMobile` có thể tắt lần lượt toàn bộ các cờ `USE_MOCK` từ Wave 1 đến Wave 5 mà không cần chỉnh sửa bất kỳ file TypeScript nào.
- Mọi bản ghi bệnh án tạo từ Mobile đều có đầy đủ bản ghi cầu nối hợp lệ trong `benhanmaydaycap`/`benhanmaydayman` và `phienkham` + `phienkhamcap`/`phienkhamman` khi bác sĩ tiếp nhận, cho phép bác sĩ dùng song song cả màn Mobile lẫn các API lâm sàng chuyên sâu nếu cần.
- Việc dồn toàn bộ DDL mới/sửa đổi của Wave 2–5 vào `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` để Task `04` áp một lần duy nhất giúp các nhánh song song ở Wave 3 (`06`, `07`) và Wave 4 (`08`, `09`, `10`) hoàn toàn không chạm lại `sql/init.sql`.
