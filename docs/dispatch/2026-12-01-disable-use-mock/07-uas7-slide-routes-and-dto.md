---
id: "07"
title: "Điều chỉnh route và chuẩn hóa DTO thang điểm /api/v1/uas7"
type: task-brief
wave: 3
size: S
status: pending
primary_skill: combo-adjust
supporting_skill: none
suggested_branch: feat/uas7-slide-compat
blocked_by:
  - ./03-epic-dynamic-record-hybrid-bridge.md
  - ./04-template-dynamic-form-and-ddl.md
blocks: []
files_owned:
  - src/main/java/com/example/drmayday/entity/DailyUasLog.java
  - src/main/java/com/example/drmayday/repository/DailyUasLogRepository.java
  - src/main/java/com/example/drmayday/features/uas7/controller/Uas7Controller.java
  - src/main/java/com/example/drmayday/features/uas7/dto/SlideUas7EligibilityResponse.java
  - src/main/java/com/example/drmayday/features/uas7/dto/SlideSubmitUas7ScoreRequest.java
  - src/main/java/com/example/drmayday/features/uas7/dto/SlideUas7HistoryEntryResponse.java
  - src/main/java/com/example/drmayday/features/uas7/service/Uas7Service.java
  - src/main/java/com/example/drmayday/features/uas7/service/impl/Uas7ServiceImpl.java
  - src/test/java/com/example/drmayday/features/uas7/controller/Uas7ControllerTest.java
  - src/test/java/com/example/drmayday/features/uas7/service/impl/Uas7ServiceImplTest.java
files_additive_hub: []
files_readonly:
  - GLOSSARY.md
  - docs/adr/0001-hybrid-dynamic-record-bridge.md
  - docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md
  - docs/epic/HANDOFF.md
  - sql/init.sql
  - src/main/java/com/example/drmayday/common/dto/BaseResponse.java
  - src/main/java/com/example/drmayday/common/exception/ErrorCode.java
  - src/main/java/com/example/drmayday/common/security/SecurityUtils.java
  - src/main/java/com/example/drmayday/entity/MedicalRecord.java
  - src/main/java/com/example/drmayday/entity/Uas7TrackingCycle.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/java/com/example/drmayday/repository/ChronicUrticariaRecordRepository.java
  - src/main/java/com/example/drmayday/repository/Uas7TrackingCycleRepository.java
  - src/main/java/com/example/drmayday/features/uas7/dto/Uas7EligibilityResponse.java
  - src/main/java/com/example/drmayday/features/uas7/dto/Uas7ScoreResponse.java
---

# 07: Điều chỉnh route và chuẩn hóa DTO thang điểm /api/v1/uas7

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-adjust`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 3 chạy song song với [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/uas7-slide-compat` tách từ `main`** *(chỉ chạy sau khi [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) đã merge vào `main`)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `07` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Mở bộ 3 endpoint chuẩn Slide 6 trên `/api/v1/uas7/eligibility`, `POST /api/v1/uas7/scores` và `GET /api/v1/uas7/history` (`uas701`, `uas702`, `uas704`) hỗ trợ lưu ghi chú `note`, trả nhẹ nhàng `HTTP 200 { eligible: false }` khi bệnh nhân chưa có hồ sơ mạn tính đang hoạt động, và trả mã `"1010"` (`409`) khi chấm trùng ngày để tắt cờ `USE_MOCK.uas7 = false` trên `DrMayDayMobile` mà vẫn giữ nguyên 100% các route `/api/v1/uas7-scores*` và `/api/v1/uas7-cycles*` cũ.
- **Yêu cầu gốc từ backlog:** Điều chỉnh `Uas7Controller`/`Uas7Service` hiện có theo chuẩn `uas7.contract.ts` và `uas7Repository.ts` của `DrMayDayMobile` bằng `combo-adjust`.

## 2. Hiện trạng & Hành vi mục tiêu

| Khía cạnh | Hành vi cũ (As-Is) | Hành vi mới (To-Be) |
| :--- | :--- | :--- |
| **Đường dẫn API** | `Uas7Controller` chỉ mở `/api/v1/uas7-scores/eligibility`, `POST /api/v1/uas7-scores`, `GET /api/v1/uas7-scores/patient/{patient_id}` và `/uas7-cycles*`. | **Giữ nguyên 100%** các route `/api/v1/uas7-scores*` và `/uas7-cycles*` cũ; mở thêm 3 route mới trên cùng `Uas7Controller`: `GET /api/v1/uas7/eligibility`, `POST /api/v1/uas7/scores`, `GET /api/v1/uas7/history`. |
| **Kiểm tra tư cách (`uas701`)** | `/uas7-scores/eligibility` ném `UAS7_NO_ACTIVE_RECORD` (`"5004"`, HTTP `400`) khi chưa có hồ sơ `MAN`, làm văng lỗi trên tab UAS7 của Mobile, và trả trường `active_record_id` thay vì `medical_record_id`. | `GET /api/v1/uas7/eligibility` **luôn trả `HTTP 200`**: khi bệnh nhân có `Active Medical Record` loại `'MAN'` (có dòng `benhanmaydayman`) → `{ "eligible": true, "medical_record_id": "<ma_ho_so>", "reason": null }`; khi chưa có hồ sơ active hoặc hồ sơ active là `'CAP'` → `{ "eligible": false, "medical_record_id": null, "reason": "..." }`. |
| **Chấm điểm hằng ngày (`uas702`)** | Nhận `{ record_id, hss_score, iss_score, date, trang_thai_dung_thuoc }`; không có cột `ghi_chu`/`thoi_diem_tao`; tự tạo chu kỳ có thể nổ `5006` (`UAS7_OVERLAPPING_CYCLE`); trùng ngày ném `"5002"`. | `POST /api/v1/uas7/scores` nhận `{ medical_record_id, score_date, hss7, iss7, note? }`: kiểm tra `hss7`/`iss7` trong `[0..3]`, lưu `ghi_chu = note`, `thoi_diem_tao = now`. Nếu bệnh nhân đang có chu kỳ `DANG_THEO_DOI` bao phủ `score_date` thì gắn `ma_chu_ky` + `ngay_thu_may_trong_chu_ky`, ngược lại để `ma_chu_ky = NULL` và `ngay_thu_may_trong_chu_ky = NULL` (không tự ép mở chu kỳ gây lỗi `5006` chồng lấn khi nhập bù ngày quá khứ). Trùng `(ma_benh_nhan, score_date)` bắt buộc ném `SLIDE_CONFLICT` (`"1010"`, HTTP `409`). |
| **Lịch sử điểm (`uas704`)** | Chỉ có `GET /uas7-scores/patient/{patient_id}` sắp xếp `DESC`, trả các khóa tiếng Việt (`uas7_id`, `record_id`, `hss_score`, `iss_score`, `total_score`, `ngay_cham_diem`). | `GET /api/v1/uas7/history` nhận query tùy chọn `medical_record_id`, `patient_id`, `from_date`, `to_date` → trả mảng `SlideUas7HistoryEntryResponse[]` sắp xếp **tăng dần (`ASC`) theo `score_date`** với schema `{ id, medical_record_id?, score_date, hss7, iss7, daily_total, note, created_at }`. |

- **Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ (từ `HANDOFF.md` & `uas7Repository.ts`):**
  - **Không trả `400` trên `uas701`:** `GET /api/v1/uas7/eligibility` luôn trả `HTTP 200` `{ eligible, medical_record_id, reason }` kể cả khi bệnh nhân chưa có hồ sơ hoặc đang mang hồ sơ cấp tính `'CAP'`.
  - **Khóa Zod `Uas7HistoryEntry` & `@JsonInclude(NON_NULL)` trên `medical_record_id`:** Trong `uas7Repository.ts` (dòng 64–68), `medical_record_id` được khai báo `.optional()` (**không có `.nullable()`**!). Hãy đặt `@JsonInclude(JsonInclude.Include.NON_NULL)` cho `medicalRecordId` trong `SlideUas7HistoryEntryResponse` để nếu có bản ghi nhật ký cũ `ma_ho_so_man == null`, trường `medical_record_id` được lược bỏ thay vì xuất `null` gây gãy Zod.
  - **Bẫy cột generated `diem_uas_ngay`:** Trong `DailyUasLog`, `dailyUasScore` (`diem_uas_ngay`) là cột `GENERATED ALWAYS AS (diem_san_phu_hss + diem_ngua_iss) STORED` (`insertable = false, updatable = false`). Khi vừa `saveAndFlush` trong unit test Mockito (chưa chạy qua PostgreSQL thật), `saved.getDailyUasScore()` có thể là `null` → bắt buộc tính fallback `daily_total = saved.getDailyUasScore() != null ? saved.getDailyUasScore().intValue() : (hss7 + iss7)`.
  - **Edge cases & Mã lỗi:**
    - Chấm lần 2 trong cùng `score_date` (kiểm tra trước bằng `existsByPatientIdAndScoreDate` và bắt luôn `DataIntegrityViolationException` trên `uq_nhatkyuas_benhnhan_ngay`): ném `ErrorCode.SLIDE_CONFLICT` (`"1010"`, HTTP `409`).
    - Khi gọi `POST /api/v1/uas7/scores`: nếu `medical_record_id` không tồn tại hoặc là loại `'CAP'` → ném `SLIDE_NOT_FOUND` (`"9994"`, `404`); nếu thuộc bệnh nhân khác (`!patientId.equals(record.getPatientId())`) → ném `SLIDE_FORBIDDEN` (`"1009"`, `403`); nếu hồ sơ đã `'completed'` hoặc `'cancelled'` → ném `SLIDE_CONFLICT` (`"1010"`, `409`).
    - Khi gọi `GET /api/v1/uas7/history`: nếu caller là `PATIENT`, mặc định lọc theo `SecurityUtils.getCurrentPersonId()` (nếu truyền `patient_id` hoặc `medical_record_id` của bệnh nhân khác → ném `"1009"` `403`); nếu caller là `DOCTOR`/`ADMIN`, cho phép truyền `patient_id` (ưu tiên `benhnhan.ma_benh_nhan`, fallback `taikhoan.ma_tai_khoan -> ma_nguoi`) hoặc `medical_record_id`.

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `src/main/java/com/example/drmayday/entity/DailyUasLog.java` | `DailyUasLog` | Sửa | Bổ sung ánh xạ `@Column(name = "ghi_chu") private String note;` và `@Column(name = "thoi_diem_tao") private OffsetDateTime createdAt;` |
| `src/main/java/com/example/drmayday/repository/DailyUasLogRepository.java` | `DailyUasLogRepository` | Sửa | Thêm query lọc theo `patientId`, `chronicMedicalRecordId` (nullable), `fromDate`, `toDate` sắp xếp `ORDER BY d.scoreDate ASC, d.dailyUasLogId ASC` |
| `src/main/java/com/example/drmayday/features/uas7/dto/SlideUas7EligibilityResponse.java` | `SlideUas7EligibilityResponse` | Tạo mới | `{ eligible, medical_record_id, reason }` |
| `src/main/java/com/example/drmayday/features/uas7/dto/SlideSubmitUas7ScoreRequest.java` | `SlideSubmitUas7ScoreRequest` | Tạo mới | `{ medical_record_id, score_date, hss7, iss7, note }` |
| `src/main/java/com/example/drmayday/features/uas7/dto/SlideUas7HistoryEntryResponse.java` | `SlideUas7HistoryEntryResponse` | Tạo mới | `{ id, medical_record_id (NON_NULL), score_date, hss7, iss7, daily_total, note, created_at }` |
| `src/main/java/com/example/drmayday/features/uas7/controller/Uas7Controller.java` | `Uas7Controller` | Sửa | Mở `/uas7/eligibility`, `POST /uas7/scores`, `GET /uas7/history`; giữ nguyên 7 endpoint cũ |
| `src/main/java/com/example/drmayday/features/uas7/service/Uas7Service.java` | `Uas7Service`, `Uas7ServiceImpl` | Sửa | Bổ sung 3 hàm Slide mới cạnh các hàm cũ (không đổi hành vi hàm cũ) |
| `src/test/java/com/example/drmayday/features/uas7/controller/Uas7ControllerTest.java` | `Uas7ControllerTest` | Test (sửa) | Giữ nguyên toàn bộ test cũ + bổ sung test cho 3 endpoint `/api/v1/uas7/*` |
| `src/test/java/com/example/drmayday/features/uas7/service/impl/Uas7ServiceImplTest.java` | `Uas7ServiceImplTest` | Test (sửa) | Giữ nguyên toàn bộ test cũ + bổ sung test `eligible = false` (`200`), lưu `note`, trùng ngày `"1010"`, lịch sử `ASC` |
| `src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java` | `MedicalRecordRepository` | Chỉ đọc | Tái sử dụng hàm có sẵn `findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc` |

- **State / Type / API / Event contract:**
  - `GET /api/v1/uas7/eligibility` → `200 OK` `{ "code": "1000", "data": { "eligible": false, "medical_record_id": null, "reason": "Bạn chưa có hồ sơ mề đay mạn tính đang hoạt động." } }`.
  - `POST /api/v1/uas7/scores` → `201 Created` `{ "code": "1001", "data": { "id": "15", "medical_record_id": "2", "score_date": "2026-12-01", "hss7": 2, "iss7": 1, "daily_total": 3, "note": "Ngứa nhẹ buổi tối", "created_at": "2026-12-01T04:00:00Z" } }`.
  - `GET /api/v1/uas7/history?medical_record_id=2&from_date=2026-11-25&to_date=2026-12-01` → `200 OK` `{ "code": "1000", "data": [SlideUas7HistoryEntryResponse] }`.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` (mục 4.3), `docs/epic/HANDOFF.md`, `../DrMayDayMobile/src/contracts/uas7.contract.ts`, `../DrMayDayMobile/src/features/uas7/api/uas7Repository.ts`.
- **Độ tươi ngữ cảnh**: Khảo sát ngày `2026-12-01`; đối chiếu `git diff` sau khi [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) merge vào `main` trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:**
  - [./03-epic-dynamic-record-hybrid-bridge.md](./03-epic-dynamic-record-hybrid-bridge.md) *(đã merge)* — Quy ước tư cách UAS7 chỉ dành cho `Active Medical Record` loại `'MAN'` và hành vi gắn chu kỳ mềm.
  - [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — Đã bổ sung cột `ghi_chu` và `thoi_diem_tao` vào bảng `nhatkyuashangngay` trong `sql/init.sql`.
- **Bàn giao cho `blocks`:** Không có.
- **Lưu ý chồng lấn (Overlap):** Rời nhau 100% với [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) ở cùng Wave 3: task `07` tuyệt đối không sửa `MedicalRecord.java`, `MedicalRecordRepository.java`, `SecurityConfig.java`, `GlobalExceptionHandler.java` hay `sql/init.sql`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Không thay đổi hành vi hoặc mã lỗi (`5002`, `5003`, `5004`, `5006`) của các endpoint cũ `/api/v1/uas7-scores*` và `/api/v1/uas7-cycles*`.
- Không sửa `sql/init.sql` hoặc code ngoài `files_owned`.
- Không chạm vào code `DrMayDayMobile`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `GET /api/v1/uas7/eligibility` trả `HTTP 200` `{ eligible: true, medical_record_id, reason: null }` khi bệnh nhân có hồ sơ `'MAN'` đang hoạt động, và trả `HTTP 200` `{ eligible: false, medical_record_id: null, reason }` khi chưa có hồ sơ hoặc chỉ có hồ sơ `'CAP'`.
- [ ] `POST /api/v1/uas7/scores` lưu đầy đủ `hss7`, `iss7`, `score_date`, `note`, gắn chu kỳ `DANG_THEO_DOI` nếu khớp ngày (hoặc để `ma_chu_ky = NULL` nếu chưa có chu kỳ bao phủ mà không báo lỗi `5006`), và trả `"1010"` (`409`) khi chấm trùng `score_date`.
- [ ] `GET /api/v1/uas7/history` lọc đúng theo `medical_record_id`, `patient_id`, `from_date`, `to_date` và trả danh sách tăng dần theo `score_date`.
- [ ] Toàn bộ test cũ trong `Uas7ControllerTest` và `Uas7ServiceImplTest` giữ nguyên xanh 100% (0 test cũ bị gãy).

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=Uas7ControllerTest,Uas7ServiceImplTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng (sau khi cả Wave 3 `06` và `07` merge lên `main`, tắt cờ `USE_MOCK.uas7 = false`).

## 7. Điểm mở đầu cho `combo-adjust`

- Đọc `Uas7ControllerTest.java` và `Uas7ServiceImplTest.java` trước tiên: không có test cũ nào cần fail có chủ đích vì 3 route `/api/v1/uas7/*` tách riêng khỏi `/api/v1/uas7-scores*`; cần lưu ý khi thêm field mới (`note`, `createdAt`) vào `@Builder` của `DailyUasLog` không được phá vỡ các lệnh `.builder()` sẵn có.
- 2 điểm cần chốt nhanh ở pha `grilling`:
  1. Trên `GET /api/v1/uas7/eligibility`, cho phép cả `@PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")` (với `DOCTOR`/`ADMIN` chưa truyền `patient_id` trả `eligible: false`, hoặc hỗ trợ optional `?patient_id=`) hay giữ cho `PATIENT`/`BENH_NHAN`? (Gợi ý: mở `isAuthenticated()` và nếu không phải `PATIENT` mà không có `patient_id` thì trả `eligible: false` nhẹ nhàng).
  2. Kiểm tra điều kiện ngày tương lai trên `POST /api/v1/uas7/scores` (`score_date > LocalDate.now()`): trả `INVALID_PARAMETER_VALUE` (`"2003"`, HTTP `400` → Mobile map sang `'1003'`) khớp `isValidScoreDate` phía Mobile.
