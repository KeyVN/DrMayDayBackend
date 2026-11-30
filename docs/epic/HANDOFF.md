# Tài liệu Bàn giao Epic 03 sang Resume Dispatch (`HANDOFF`)

## 1. Bối cảnh Nén & Kết quả Đã Khóa

Epic `03` đã giải quyết trọn vẹn điểm lệch kiến trúc lớn nhất giữa `DrMayDayMobile` (biểu mẫu động 4 tầng, liên kết ảnh 2 pha, hợp đồng Zod chuẩn Slide) và `DrMayDayBackend` (12+ bảng lâm sàng cột cứng kèm khóa ngoại 2 chiều `DEFERRABLE INITIALLY DEFERRED` trong `sql/init.sql`) mà **không sửa code `DrMayDayMobile`** và **không phá vỡ 514 test hiện hữu của `DrMayDayBackend`**.

### Danh mục tài liệu chuẩn (Source of Truth cho Wave 2–5)
- Từ điển miền nghiệp vụ: [GLOSSARY.md](../../GLOSSARY.md)
- Quyết định kiến trúc (ADR): [0001-hybrid-dynamic-record-bridge.md](../adr/0001-hybrid-dynamic-record-bridge.md)
- Đặc tả liên module & hợp đồng API: [DYNAMIC_RECORD_BRIDGE_SPEC.md](./DYNAMIC_RECORD_BRIDGE_SPEC.md)
- Gói DDL tổng cho Wave 2–5 (PostgreSQL 16): [CONSOLIDATED_MOBILE_COMPAT_DDL.sql](./CONSOLIDATED_MOBILE_COMPAT_DDL.sql)
- Phân rã 7 ticket thi công (`04, 06..11`): [TICKETS.md](./TICKETS.md)
- Bảng điều phối tổng thể: [00-INDEX.md](../dispatch/2026-12-01-disable-use-mock/00-INDEX.md)

---

## 2. Checklist Kiểm tra Chéo với các Zod Schema trên `DrMayDayMobile`

Các phiên thực thi Wave 2–5 bắt buộc đối chiếu từng trường JSON phản hồi với bảng kiểm tra chéo dưới đây trước khi kết thúc ticket:

| Ticket / Wave | File Zod / Repository bên `DrMayDayMobile` | Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ |
| :--- | :--- | :--- |
| **`04` (Wave 2)**<br>`USE_MOCK.template` | `src/features/dynamic-form/api/templateRepository.ts`<br>`src/features/dynamic-form/components/QuestionItem.tsx` | - `Template`: `{ id, name, description, version, is_active, sections[] }` (`filled_by`: `'patient'\|'doctor'\|'patdoc'`, `question_type`: `'text'\|'number'\|'date'\|'radio'\|'checkbox'\|'image_upload'`).<br>- `AnswerImageLink`: `{ id, medical_record_id?, question_id, option_value, attachment_id, attachment: { id, file_url, ... }, created_at }`.<br>- **Bẫy 2 pha**: `POST /api/v1/answer-images` được gọi khi `medical_record_id` còn `undefined`; vượt `max_images` bắt buộc trả mã `"1008"`. |
| **`06` (Wave 3)**<br>`USE_MOCK.medicalRecord`<br>`USE_MOCK.doctor` | `src/features/medical-record/api/patientRecordRepository.ts`<br>`src/features/doctor/api/doctorPendingRepository.ts`<br>`src/features/doctor/api/doctorCaseDetailRepository.ts` | - Phân trang chuẩn Slide: `{ items, page, limit, total_records, total_pages }` (`page` 1-based, **không** trả `content/number/totalElements`).<br>- `MedicalRecordSummary`: `{ id, patient_id, patient_name, template_id, template_name, assigned_doctor_id, assigned_doctor_name, status, instructions, created_at, updated_at, completed_at }`.<br>- **Bẫy lệch ID client guard**: `assigned_doctor_id` trên JSON **phải trả `taikhoan.ma_tai_khoan`** của bác sĩ (khớp `session.user.id` trong `authMapper.ts` và `clinicalRepository.ts`), trong khi FK DB lưu `nhanvien.ma_nhan_vien`.<br>- **Bẫy lọc `patient_id`**: Ô tìm kiếm hàng đợi Bác sĩ gửi cả chuỗi tên bệnh nhân vào query `patient_id` → không ép `Long.parseLong` cứng.<br>- **Bẫy mã lỗi**: `AccessDeniedException` trả `"1009"` (`403`, không trả `"3102"`), tranh chấp `claim` hoặc sửa/đóng hồ sơ đã kết thúc trả `"1010"` (`409`). |
| **`07` (Wave 3)**<br>`USE_MOCK.uas7` | `src/features/uas7/api/uas7Repository.ts` | - `GET /api/v1/uas7/eligibility` luôn trả `HTTP 200` `{ eligible, medical_record_id, reason }` (không trả `400` khi chưa có hồ sơ `MAN`).<br>- `Uas7HistoryEntry`: `{ id, medical_record_id, score_date, hss7, iss7, daily_total, note, created_at }`; chấm trùng ngày trả `"1010"` (`409`). |
| **`08` (Wave 4)**<br>`USE_MOCK.lesion` | `src/features/lesion/api/lesionRepository.ts`<br>`src/features/lesion/screens/LesionEpisodeListScreen.tsx` | - **Bẫy chuỗi cứng `"mr-active-001"`**: Khi mở từ `PatientTabs`, Mobile gửi `medical_record_id = "mr-active-001"` → Backend phải giải tham chiếu sang hồ sơ active (`CAP` hoặc `MAN`) của bệnh nhân hiện tại (chưa có active → `"9994"` `404`; hồ sơ đã đóng → `"1010"` `409`).<br>- `lphoto02` mở tại `GET /api/v1/lesion-photos/location/{location_id}` kèm `attachment: { id, file_url }` và `annotated_url`. |
| **`09` (Wave 4)**<br>`USE_MOCK.clinical` (1/2) | `src/features/clinical/api/clinicalRepository.ts`<br>`src/features/medical-record/api/patientRecordRepository.ts` | - `POST /api/v1/prescriptions` nhận `{ medical_record_id, note, items: [{ medicine_name, dosage, frequency, duration, instruction }] }`, tự gắn `phienkham` cầu nối và lưu `medicine_name` vào `ten_thuoc_bo_sung`.<br>- `GET /api/v1/prescriptions/medical-record/{id}` trả `PrescriptionRecord[]`; kiểm tra quyền bệnh nhân bằng `getCurrentPersonId()`. |
| **`10` (Wave 4)**<br>`USE_MOCK.clinical` (2/2) | `src/features/clinical/api/clinicalRepository.ts` | - `LabRequestRecord`: `{ id, medical_record_id, note, created_at, items: [{ id, test_name, description, result_id, result_value, result_note, updated_at }] }`.<br>- `PUT /api/v1/lab-requests/items/{id}/result` kiểm tra đúng bác sĩ phụ trách (`"1009"`), ca chưa đóng (`"1010"`), và phát `LabResultRecordedEvent`. |
| **`11` (Wave 5)**<br>`USE_MOCK.notifications` | `src/features/notifications/api/notificationRepository.ts`<br>`src/features/notifications/services/deepLinkRouter.ts` | - `NotificationItem`: `{ id, title, body, type: 'appointment'\|'lab_result'\|'general', reference_id, is_read, created_at }`.<br>- **Bẫy Deep-link**: Thông báo kết quả xét nghiệm phải đặt `type = 'lab_result'` và `reference_id = 'patient_lab:' + medicalRecordId` (không đặt `labRequestId`). |

---

## 3. Suggested Skills & Trình tự Kích hoạt Phiên Tiếp theo

1. **Hoàn tất và Merge Wave 1 trên `main`**:
   - Merge PR/nhánh của cả 3 mục Wave 1 (`01`, `02` và `03` `docs/epic-dynamic-record-bridge`) vào `main`, dọn các git worktree Wave 1, đánh dấu `[x]` cho `01`, `02`, `03` trong [00-INDEX.md](../dispatch/2026-12-01-disable-use-mock/00-INDEX.md) trên `main` và chạy `.\mvnw.cmd test`.
2. **Kích hoạt `combo-dispatch` (Chế độ Resume Dispatch)**:
   - Mở một phiên chat mới sạch context tại `d:\DrMayDay\DrMayDayBackend` (nhánh `main`), gọi skill **`combo-dispatch`** trỏ vào `docs/dispatch/2026-12-01-disable-use-mock/00-INDEX.md` kèm tài liệu bàn giao `docs/epic/HANDOFF.md` và `docs/epic/TICKETS.md` để xuất chi tiết các brief thi công Wave 2–5 (`04-template-dynamic-form-and-ddl.md`, `06..11`).
3. **Kích hoạt thực thi từng Ticket (Ticket đầu tiên cần làm: `04`)**:
   - Với từng ticket đã xuất brief, mở phiên chat mới sạch context (kèm `using-git-worktrees` khi chạy song song trong cùng Wave) và gọi:
     - **`combo-feature`** (cho `04`, `05`, `06`, `08`, `10`, `11`) hoặc **`combo-adjust`** (cho `07`, `09`) theo đúng chỉ định trong `00-INDEX.md`;
     - Hoặc gọi trực tiếp **`implement`** (`tdd` → `code-review` → commit) / **`implement-spec`** nếu muốn chạy luồng thực thi gọn nhẹ bám trực tiếp vào [DYNAMIC_RECORD_BRIDGE_SPEC.md](./DYNAMIC_RECORD_BRIDGE_SPEC.md) và [TICKETS.md](./TICKETS.md).
