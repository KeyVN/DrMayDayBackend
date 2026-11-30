# Phân rã Ticket Thi công Cầu nối Lai (`TICKETS`)

Tài liệu này phân rã Epic `03` thành 7 tracer-bullet vertical-slice tickets (`04`, `06`, `07`, `08`, `09`, `10`, `11`) khớp trực tiếp với lộ trình Wave 2–5 tại [00-INDEX.md](../dispatch/2026-12-01-disable-use-mock/00-INDEX.md) và đặc tả [DYNAMIC_RECORD_BRIDGE_SPEC.md](./DYNAMIC_RECORD_BRIDGE_SPEC.md).

```mermaid
flowchart LR
  W1_01["01: Auth Signup & Slide ErrorCodes (Wave 1)"] --> T06["06: MedicalRecord & Doctor Case Bridge (Wave 3)"]
  W1_02["02: Media Image Attachments (Wave 1)"] --> T04["04: Template 4-tier, Answer Images & Consolidated DDL (Wave 2)"]
  W1_02 --> T08["08: Lesion 3-tier API & mr-active-001 Alias (Wave 4)"]
  E03["03: Epic Hybrid Bridge & Consolidated DDL (Wave 1)"] --> T04
  E03 --> T06
  E03 --> T07["07: UAS7 Slide Routes & DTO (Wave 3)"]
  T04 --> T06
  T04 --> T07
  T04 --> T08
  T04 --> T09["09: Prescription Slide Adapter (Wave 4)"]
  T04 --> T10["10: Lab Request Module & Event Seam (Wave 4)"]
  T06 --> T08
  T06 --> T09
  T06 --> T10
  T10 --> T11["11: Notifications, Device Tokens & Lab Listener (Wave 5)"]
```

---

## 04: Xây mới Module Biểu mẫu động 4 tầng, Liên kết ảnh 2 pha & Áp Gói DDL Tổng

- **Wave**: `2` (chạy song song an toàn với `05-doctor-patients-search-and-create.md`)
- **Nhánh gợi ý**: `feat/template-dynamic-form`
- **Skill đề xuất**: `combo-feature`
- **Blocked by**: `02` (Media Image Attachments), `03` (Epic Hybrid Record Bridge)
- **Status**: `ready-for-agent` *(sau khi Wave 1 merge)*

**What to build:**
Áp dụng một lần duy nhất toàn bộ gói DDL tương thích Mobile (`CONSOLIDATED_MOBILE_COMPAT_DDL.sql`) vào `sql/init.sql` (kèm đồng bộ khởi tạo mẫu biểu mẫu trong `DatabaseSeeder` khi chạy môi trường dev), đồng thời cung cấp trọn bộ API đọc biểu mẫu động 4 tầng (`Template → Template Section → Template Question → Template Option`) và quản lý `Answer Image Link` 2 pha (`tmpl02`, `tmpl03`, `sec01`, `ques01`, `ansimg01`, `ansimg03`, `ansimg04`) để tắt cờ `USE_MOCK.template = false` trên `DrMayDayMobile`.

**Ranh giới không chồng lấn (Seam cho các Wave sau):**
- Độc quyền cập nhật `sql/init.sql` và `DatabaseSeeder.java` ở Wave 2; các ticket `06..11` ở Wave 3–5 tuyệt đối không sửa lại `sql/init.sql`.
- Khởi tạo sẵn các Entity/Repository của cây biểu mẫu (`FormTemplate`, `FormSection`, `FormQuestion`, `FormQuestionOption`) và `AnswerImage` để Ticket `06` tái sử dụng trực tiếp mà không đụng lại package `features/template`.

**Acceptance criteria:**
- [ ] `sql/init.sql` tích hợp đầy đủ `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` (kèm seed `'tmpl-urticaria-v1'` loại `MAN`, `'tmpl-urticaria-acute-v1'` loại `CAP`, và `cq-1`/`cq-2`).
- [ ] `GET /api/v1/templates`, `GET /api/v1/templates/{id}`, `GET /api/v1/templates/{id}/sections` và `GET /api/v1/sections/{id}/questions` trả đúng cây biểu mẫu theo thứ tự `order`, hỗ trợ điều kiện rẽ nhánh `parent_question_id` / `show_if_answer` / `condition_rules`, trả `"9994"` (`404`) khi không tồn tại.
- [ ] `POST /api/v1/answer-images` hoạt động được cả khi `medical_record_id` là `null` (lúc đang soạn phiếu mới) lẫn khi đã có `medical_record_id`, chặn vượt `max_images` bằng mã `"1008"` (`400`); `GET /api/v1/answer-images` và `DELETE /api/v1/answer-images/{id}` hoạt động đúng mà không xóa `Media Attachment` vật lý trong `tepdinhkem`.
- [ ] Toàn bộ test mới của module `template` và 514+ test hiện hữu pass 100%.

---

## 06: Thi công Cầu nối Bệnh án động, Điều phối Ca khám Bác sĩ & Chuẩn hóa `403 → 1009`

- **Wave**: `3` (chạy song song an toàn với `07`)
- **Nhánh gợi ý**: `feat/medical-record-dynamic-bridge`
- **Skill đề xuất**: `combo-feature`
- **Blocked by**: `01` (Auth Signup & Slide ErrorCodes), `03` (Epic Hybrid Record Bridge), `04` (Template 4-tier & DDL)
- **Status**: `ready-for-agent` *(sau khi Wave 2 merge)*

**What to build:**
Hoàn thiện toàn bộ luồng phân loại, khởi tạo, tra cứu, cập nhật câu trả lời của `Patient` và điều phối hàng đợi `claim`/`close` của `Doctor` trên `/api/v1/medical-records*` (`medrec01..08`, `medrec10`, `medrec11`, `medrec13`), tự động sinh bản ghi cầu nối `Acute Urticaria Record`/`Chronic Urticaria Record` và `Medical Visit` (kèm subtype), ánh xạ 2 chiều `assigned_doctor_id` (`ma_tai_khoan` trên JSON ↔ `ma_nhan_vien` trong DB), và chuẩn hóa HTTP `403` mặc định sang `"1009"` để tắt đồng thời `USE_MOCK.medicalRecord = false` và `USE_MOCK.doctor = false` (cùng Ticket `05`).

**Ranh giới không chồng lấn (Seam cho Wave 3 & Wave 4):**
- Độc quyền mở rộng `MedicalRecord.java` và `MedicalRecordRepository.java` trong Wave 3 (bổ sung sẵn `findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc` trên `MedicalRecordRepository` để Ticket `08` ở Wave 4 chỉ đọc).
- Cung cấp hàm cầu nối dùng chung `ensurePrimaryVisitBridge(recordId, doctorPersonId)` (khởi tạo đồng bộ `phienkham` + `phienkhamcap`/`phienkhamman`, đồng thời sửa luôn thiếu sót subtype trong `ExamServiceImpl.createExam`) để Ticket `09` ở Wave 4 gọi lại khi kê đơn.
- Giữ nguyên 100% `PatientMedicalRecordController`, `ExamController` và các endpoint chuyên khoa cột cứng.

**Acceptance criteria:**
- [ ] `GET /api/v1/medical-records/classify-questions` và `POST /api/v1/medical-records/classify` định tuyến chính xác `< 6 tuần` sang `'tmpl-urticaria-acute-v1'` (`CAP`) và `>= 6 tuần` sang `'tmpl-urticaria-v1'` (`MAN`).
- [ ] `POST /api/v1/medical-records` khởi tạo đồng bộ `hosobenhan` + bản ghi con `CAP`/`MAN` + `medical_record_answers`, quy thuộc các `answer_images` nháp của tài khoản hiện tại về hồ sơ mới (dọn các liên kết nháp bị strip), và chặn tạo trùng khi bệnh nhân đã có `Active Medical Record` với mã `"1010"` (`409`).
- [ ] `GET /api/v1/medical-records`, `GET /api/v1/medical-records/my-records`, `GET /api/v1/medical-records/{id}/summary`, `GET /api/v1/medical-records/{id}` trả đúng schema Slide (hỗ trợ lọc `patient_id` theo cả số lẫn chuỗi con họ tên, và suy diễn `template_id` mặc định cho hồ sơ cũ `template_id IS NULL`).
- [ ] `POST /api/v1/medical-records/{id}/claim` khóa chống tranh chấp (`status != 'pending'` → `"1010"` `409`), tự tạo cầu nối `phienkham` + `phienkhamcap`/`phienkhamman`, và trả `assigned_doctor_id` theo `ma_tai_khoan` của bác sĩ khớp `session.user.id` trên Mobile.
- [ ] `PUT /api/v1/medical-records/{id}/answers` và `POST /api/v1/medical-records/{id}/close` kiểm tra đúng vai trò/bác sĩ phụ trách (`"1009"` `403`), chặn hồ sơ đã kết thúc (`"1010"` `409`), đồng bộ `instructions` vào `hosobenhan.dan_do` + `phienkham.dan_do` và đồng bộ mềm best-effort `q-onset-date` / `q-doctor-diagnosis`.
- [ ] `SecurityConfig` và `GlobalExceptionHandler` trả `"1009"` cho `AccessDeniedException` mà không làm gãy bất kỳ test cũ nào (kể cả `PatientMedicalRecordControllerTest` và các test kiểm tra `"3106"`).

---

## 07: Chuẩn hóa Route & DTO Thang điểm `/api/v1/uas7/*`

- **Wave**: `3` (chạy song song an toàn với `06`)
- **Nhánh gợi ý**: `feat/uas7-slide-compat`
- **Skill đề xuất**: `combo-adjust`
- **Blocked by**: `03` (Epic Hybrid Record Bridge), `04` (Template 4-tier & DDL)
- **Status**: `ready-for-agent` *(sau khi Wave 2 merge)*

**What to build:**
Mở bộ 3 endpoint chuẩn Slide tại `/api/v1/uas7/eligibility`, `/api/v1/uas7/scores` và `/api/v1/uas7/history` (`uas701`, `uas702`, `uas704`) hỗ trợ trường ghi chú `note`, trả `200 OK { eligible: false }` nhẹ nhàng khi bệnh nhân chưa có hồ sơ mạn tính đang hoạt động, và chặn chấm trùng ngày bằng mã `"1010"` (`409`) để tắt cờ `USE_MOCK.uas7 = false`, đồng thời giữ nguyên `/api/v1/uas7-scores*` và `/api/v1/uas7-cycles*` hiện hữu.

**Ranh giới không chồng lấn:**
- Chỉ sửa/thêm trong `DailyUasLog.java`, `DailyUasLogRepository.java` và package `features/uas7/**`; chỉ đọc `MedicalRecord.java` và `MedicalRecordRepository#findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc` (không chạm bất kỳ file nào thuộc quyền sở hữu của Ticket `06`).

**Acceptance criteria:**
- [ ] `GET /api/v1/uas7/eligibility` trả `HTTP 200` `{ eligible: true, medical_record_id, reason: null }` khi bệnh nhân có `Active Medical Record` loại `'MAN'`, và trả `HTTP 200` `{ eligible: false, medical_record_id: null, reason }` khi chưa có hồ sơ active hoặc hồ sơ active là `'CAP'`.
- [ ] `POST /api/v1/uas7/scores` lưu đầy đủ `hss7`, `iss7`, `score_date`, `note` (tự gắn chu kỳ `DANG_THEO_DOI` nếu khớp ngày, cho phép `ma_chu_ky = NULL` nếu chưa mở chu kỳ), trả `"1010"` (`409`) khi chấm lần 2 trong cùng `score_date`.
- [ ] `GET /api/v1/uas7/history` lọc theo `medical_record_id`, `patient_id`, `from_date`, `to_date` và trả mảng `Uas7HistoryEntry[]` tăng dần theo `score_date`; toàn bộ `Uas7ControllerTest` & `Uas7ServiceImplTest` cũ vẫn xanh 100%.

---

## 08: Theo dõi Tổn thương da 3 Tầng (`/api/v1/lesions*`, `lesion-locations*`, `lesion-photos*`)

- **Wave**: `4` (chạy song song an toàn với `09` và `10`)
- **Nhánh gợi ý**: `feat/lesion-three-tier-api`
- **Skill đề xuất**: `combo-feature`
- **Blocked by**: `02` (Media Image Attachments), `04` (Template 4-tier & DDL), `06` (MedicalRecord & Doctor Case Bridge)
- **Status**: `ready-for-agent` *(sau khi Wave 3 merge)*

**What to build:**
Cung cấp trọn bộ API theo dõi tổn thương da 3 tầng (`Lesion Episode → Lesion Location → Lesion Photo`: `/api/v1/lesions*`, `/api/v1/lesion-locations*`, `/api/v1/lesion-photos*`) hỗ trợ cả bệnh án `'CAP'` lẫn `'MAN'`, mảng JSON `context_tags`, `description`, `annotated_url`, và tự động giải tham chiếu chuỗi cứng `"mr-active-001"` từ thanh điều hướng Mobile để tắt cờ `USE_MOCK.lesion = false` mà không làm gãy `/api/v1/lesion-episodes*` cũ.

**Ranh giới không chồng lấn:**
- Chỉ sửa/thêm trên `SkinLesionEpisode.java`, `LesionLocation.java`, `LesionPhoto.java`, các repository của lesion và package `features/lesion/**`.

**Acceptance criteria:**
- [ ] `/api/v1/lesions` giải tham chiếu `medical_record_id = "mr-active-001"` (hoặc trống với `PATIENT`) sang `Active Medical Record` hiện tại của bệnh nhân (`CAP` hoặc `MAN`, tự điền thêm `ma_ho_so_man` khi là `MAN`); trả `"9994"` (`404`) nếu chưa có hồ sơ active và `"1010"` (`409`) khi tạo/sửa/xóa trên hồ sơ đã `completed`/`cancelled`.
- [ ] Lưu và trả chính xác `context_tags` (mảng chuỗi/chuỗi JSON) cùng `context_other` mà không vướng lỗi constraint `'Khac'`; hỗ trợ đầy đủ CRUD Tầng 2 (`/api/v1/lesion-locations`, `/episode/{episode_id}`) với trường `description`.
- [ ] Mở đúng route `GET /api/v1/lesion-photos/location/{location_id}` (`lphoto02`) kèm `attachment: { id, file_url }`, `annotated_url`, `milestone` (`start`/`peak`/`normal`), điểm NRS `0..10` và CRUD Tầng 3; toàn bộ `LesionEpisodeControllerTest` cũ vẫn pass 100%.

---

## 09: Adapter Đơn thuốc Chuẩn Slide (`Prescription` Slide Compat)

- **Wave**: `4` (chạy song song an toàn với `08` và `10`)
- **Nhánh gợi ý**: `feat/prescription-slide-compat`
- **Skill đề xuất**: `combo-adjust`
- **Blocked by**: `04` (Template 4-tier & DDL), `06` (MedicalRecord & Doctor Case Bridge)
- **Status**: `ready-for-agent` *(sau khi Wave 3 merge)*

**What to build:**
Mở rộng module `Prescription` để Bác sĩ phụ trách kê đơn trực tiếp từ Mobile chỉ với `medical_record_id` và danh sách thuốc tự do (`medicine_name`, `dosage`, `frequency`, `duration`, `instruction` — `rx01`), đồng thời cho phép Bệnh nhân và Bác sĩ xem danh sách đơn thuốc qua `GET /api/v1/prescriptions/medical-record/{id}`, hoàn thiện nửa đầu cờ `USE_MOCK.clinical`.

**Ranh giới không chồng lấn:**
- Chỉ sửa/thêm trên `PrescriptionItem.java` (`tan_suat_dung`, `huong_dan_su_dung`) và package `features/prescription/**`; gọi read-only hàm cầu nối `Medical Visit` từ Ticket `06`.

**Acceptance criteria:**
- [ ] Sửa lỗi kiểm tra quyền sở hữu bệnh nhân trong `PrescriptionServiceImpl` từ `getCurrentUserId()` sang `getCurrentPersonId()`.
- [ ] `POST /api/v1/prescriptions` hỗ trợ song song cả payload cũ (`record_id` + `phien_kham_id`) lẫn payload Slide (`medical_record_id`, `note`, `items[]`): kiểm tra đúng `assigned_doctor_id` (`"1009"` `403`) và hồ sơ chưa kết thúc (`"1010"` `409`), tự lấy/khởi tạo `Medical Visit` cầu nối, lưu `medicine_name` vào `ten_thuoc_bo_sung` (`ma_thuoc = NULL`), lưu `frequency` & `instruction`, trả `201 Created` khớp `PrescriptionRecord`.
- [ ] `GET /api/v1/prescriptions/medical-record/{medical_record_id}` trả mảng `PrescriptionRecord[]` cho `PATIENT` chủ hồ sơ hoặc `DOCTOR`/`ADMIN`; toàn bộ `PrescriptionControllerTest` & `PrescriptionServiceImplTest` cũ pass 100%.

---

## 10: Xây mới Module Yêu cầu Xét nghiệm Độc lập (`LabRequest`) & Seam Sự kiện

- **Wave**: `4` (chạy song song an toàn với `08` và `09`)
- **Nhánh gợi ý**: `feat/lab-request-module`
- **Skill đề xuất**: `combo-feature`
- **Blocked by**: `04` (Template 4-tier & DDL), `06` (MedicalRecord & Doctor Case Bridge)
- **Status**: `ready-for-agent` *(sau khi Wave 3 merge)*

**What to build:**
Xây dựng mới module `Lab Request` độc lập (`/api/v1/lab-requests`, `GET /api/v1/lab-requests/medical-record/{id}`, `PUT /api/v1/lab-requests/items/{id}/result`) trên 2 bảng `lab_requests` & `lab_request_items` để Bác sĩ phụ trách chỉ định danh sách hạng mục xét nghiệm tự do, nhập kết quả từng hạng mục và phát sự kiện nội bộ khi có kết quả mới, hoàn tất cờ `USE_MOCK.clinical = false` mà không chạm logic bảng cứng `Clinical Test Result`.

**Ranh giới không chồng lấn (Seam sang Wave 5):**
- Tạo mới `LabRequest.java`, `LabRequestItem.java`, các repository tương ứng và package mới `features/labrequest/**` (kèm sửa 1 dòng `getCurrentPersonId()` trong `LabResultServiceImpl.java`).
- Phát Spring event `LabResultRecordedEvent(medicalRecordId, patientPersonId, labRequestItemId, testName, resultValue)` khi nhập kết quả xét nghiệm để Ticket `11` ở Wave 5 lắng nghe mà không phải sửa lại code `LabRequestServiceImpl`.

**Acceptance criteria:**
- [ ] `POST /api/v1/lab-requests` kiểm tra đúng bác sĩ phụ trách (`"1009"` `403`) và hồ sơ chưa đóng (`"1010"` `409`), lưu phiếu cùng mảng hạng mục xét nghiệm và trả `201 Created` `LabRequestRecord`.
- [ ] `GET /api/v1/lab-requests/medical-record/{id}` cho phép `PATIENT` sở hữu hoặc `DOCTOR`/`ADMIN` đọc danh sách phiếu kèm kết quả từng hạng mục.
- [ ] `PUT /api/v1/lab-requests/items/{id}/result` cập nhật `result_value`, `result_note`, `updated_at`, sinh `result_id` khác rỗng và phát `LabResultRecordedEvent` (trả `"9994"` nếu sai ID hạng mục, `"1009"` nếu sai bác sĩ phụ trách, `"1010"` nếu ca đã đóng); toàn bộ `LabResultControllerTest` cũ vẫn pass 100%.

---

## 11: Xây mới Module Thông báo, Thiết bị FCM & Listener Kết quả Xét nghiệm

- **Wave**: `5`
- **Nhánh gợi ý**: `feat/notifications-fcm-inbox`
- **Skill đề xuất**: `combo-feature`
- **Blocked by**: `10` (Lab Request Module)
- **Status**: `ready-for-agent` *(sau khi Wave 4 merge)*

**What to build:**
Xây dựng module đăng ký `Device Token` (`POST /api/v1/device-tokens` — `token01`) và quản lý hộp thư `Notification` (`GET /api/v1/notifications`, `PUT /api/v1/notifications/{id}/read`, `DELETE /api/v1/notifications/{id}` — `notif01`, `notif02`, `notif04`), tích hợp listener lắng nghe `LabResultRecordedEvent` để tự động tạo thông báo `lab_result` chuẩn deep-link và gửi qua port FCM có fallback an toàn, tắt cờ cuối cùng `USE_MOCK.notifications = false`.

**Acceptance criteria:**
- [ ] `POST /api/v1/device-tokens` lưu/cập nhật idempotent theo `(ma_tai_khoan, fcm_token)` với `device_type IN ('android', 'ios')` và trả `{ fcm_token, device_type }`.
- [ ] `GET /api/v1/notifications` trả phân trang `{ items, page, limit, total_records, total_pages }` của tài khoản hiện tại; `PUT /api/v1/notifications/{id}/read` và `DELETE /api/v1/notifications/{id}` kiểm tra đúng chủ sở hữu tài khoản (`"9994"` / `"1009"`).
- [ ] Khi nhận `LabResultRecordedEvent`, nếu bệnh nhân có tài khoản đăng nhập (`taikhoan`), hệ thống tự tạo thông báo có `type = 'lab_result'` và `reference_id = 'patient_lab:' + medicalRecordId` khớp tuyệt đối `deepLinkRouter.ts` của `DrMayDayMobile`, đồng thời gọi `PushNotificationSender` (mặc định log no-op khi chưa cấu hình thông tin xác thực Firebase).
