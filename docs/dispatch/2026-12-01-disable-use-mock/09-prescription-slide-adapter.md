---
id: "09"
title: "Điều chỉnh PrescriptionController theo chuẩn Slide và tự gắn cầu nối phiên khám"
type: task-brief
wave: 4
size: M
status: pending
primary_skill: combo-adjust
supporting_skill: none
suggested_branch: feat/prescription-slide-compat
blocked_by:
  - ./04-template-dynamic-form-and-ddl.md
  - ./06-medical-record-and-doctor-case-bridge.md
blocks: []
files_owned:
  - src/main/java/com/example/drmayday/entity/PrescriptionItem.java
  - src/main/java/com/example/drmayday/features/prescription/controller/PrescriptionController.java
  - src/main/java/com/example/drmayday/features/prescription/dto/CreatePrescriptionRequest.java
  - src/main/java/com/example/drmayday/features/prescription/dto/PrescriptionItemRequest.java
  - src/main/java/com/example/drmayday/features/prescription/dto/SlidePrescriptionItemResponse.java
  - src/main/java/com/example/drmayday/features/prescription/dto/SlidePrescriptionRecordResponse.java
  - src/main/java/com/example/drmayday/features/prescription/service/PrescriptionService.java
  - src/main/java/com/example/drmayday/features/prescription/service/impl/PrescriptionServiceImpl.java
  - src/test/java/com/example/drmayday/features/prescription/controller/PrescriptionControllerTest.java
  - src/test/java/com/example/drmayday/features/prescription/service/PrescriptionServiceImplTest.java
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
  - src/main/java/com/example/drmayday/entity/MedicalVisit.java
  - src/main/java/com/example/drmayday/entity/Prescription.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/java/com/example/drmayday/repository/MedicalVisitRepository.java
  - src/main/java/com/example/drmayday/repository/PrescriptionRepository.java
  - src/main/java/com/example/drmayday/repository/PrescriptionItemRepository.java
  - src/main/java/com/example/drmayday/features/medicalrecord/service/ExamService.java
---

# 09: Điều chỉnh PrescriptionController theo chuẩn Slide và tự gắn cầu nối phiên khám

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-adjust`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 4 chạy song song với [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) và [./10-lab-request-module.md](./10-lab-request-module.md) — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/prescription-slide-compat` tách từ `main`** *(chỉ chạy sau khi [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) đã merge vào `main`)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `09` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Mở rộng module `Prescription` thành bộ chuyển đổi hai chế độ (dual-mode adapter) để Bác sĩ phụ trách kê đơn thuốc trực tiếp từ `DrMayDayMobile` chỉ với `medical_record_id` và danh sách thuốc tự do (`medicine_name`, `dosage`, `frequency`, `duration`, `instruction` — `rx01`), đồng thời mở `GET /api/v1/prescriptions/medical-record/{id}` cho cả Bệnh nhân và Bác sĩ, hoàn thiện nửa đầu cờ `USE_MOCK.clinical = false` mà không làm gãy bất kỳ test cũ nào của `/api/v1/prescriptions*`.
- **Yêu cầu gốc từ backlog:** Điều chỉnh `PrescriptionController`/`PrescriptionServiceImpl` theo chuẩn `clinical.contract.ts`, `clinicalRepository.ts` và `patientRecordRepository.ts` của Mobile bằng `combo-adjust`.

## 2. Hiện trạng & Hành vi mục tiêu

| Khía cạnh | Hành vi cũ (As-Is) | Hành vi mới (To-Be) |
| :--- | :--- | :--- |
| **`POST /api/v1/prescriptions`** | Chỉ nhận `{ record_id, phien_kham_id, ngay_ke_don, trang_thai_don, ghi_chu_dieu_tri, items: [{ ma_thuoc, ten_thuoc_bo_sung, lieu_dung, thoi_gian_dung }] }`; phân quyền chỉ khai báo `hasAnyRole('ADMIN','BAC_SI')` (thiếu `'DOCTOR'`). | Mở rộng `@PreAuthorize("hasAnyRole('ADMIN','BAC_SI','DOCTOR')")`. Nếu body mang `medical_record_id` (luồng Slide `rx01`), chuyển sang `createSlidePrescription`: kiểm tra đúng bác sĩ phụ trách (`"1009"` `403`) và ca khám chưa đóng (`"1010"` `409`), tự lấy/khởi tạo `Medical Visit` cầu nối qua `ExamService#ensurePrimaryVisitBridge`, lưu `note` → `ghi_chu_dieu_tri`, lưu `medicine_name` → `ten_thuoc_bo_sung` (`ma_thuoc = NULL`), `dosage` → `lieu_dung`, `frequency` → `tan_suat_dung`, `duration` → `thoi_gian_dung`, `instruction` → `huong_dan_su_dung`, trả `201 Created` `SlidePrescriptionRecordResponse`. Nếu body mang `record_id` (luồng cũ), giữ nguyên 100% hành vi và kiểu trả về `PrescriptionResponse`. |
| **Tra cứu đơn thuốc theo hồ sơ** | Chỉ có `GET /api/v1/prescriptions?record_id=&phien_kham_id=` trả khóa tiếng Việt (`prescription_id`, `ngay_ke_don`, `lieu_dung`). | Giữ nguyên `GET /api/v1/prescriptions`; bổ sung `GET /api/v1/prescriptions/medical-record/{medical_record_id}` trả mảng `SlidePrescriptionRecordResponse[]` (`{ id, medical_record_id, note, created_at, items: [{ id, medicine_name, dosage, frequency, duration, instruction }] }`). |
| **Kiểm tra quyền sở hữu Bệnh nhân** | `PrescriptionServiceImpl#checkPatientAccessToRecord` đang chỉ kiểm `hasRole("BENH_NHAN")` và so nhầm `record.getPatientId()` với `SecurityUtils.getCurrentUserId()` (`ma_tai_khoan`) thay vì `getCurrentPersonId()` (`ma_benh_nhan`). | Kiểm tra cả `hasRole("BENH_NHAN") \|\| hasRole("PATIENT")` và so sánh `record.getPatientId()` với **`SecurityUtils.getCurrentPersonId()`** (trên route Slide mới ném `"1009"` `403`, trên route cũ giữ nguyên `"3106"` để không làm gãy test cũ). |

- **Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ (từ `HANDOFF.md`, `clinicalRepository.ts` & Jackson 3):**
  - **Bẫy Jackson 3 `FAIL_ON_UNKNOWN_PROPERTIES` trên cùng endpoint `POST /api/v1/prescriptions`:** Spring Boot 4.2.0 dùng `tools.jackson.databind` và `GlobalExceptionHandler` đang bắt `UnrecognizedPropertyException` trả `"2003"` (*Trường không được hỗ trợ*). Vì vậy `CreatePrescriptionRequest` và `PrescriptionItemRequest` bắt buộc khai báo tường minh các `@JsonProperty` của cả hai luồng (`medical_record_id`, `note`, `medicine_name`, `dosage`, `frequency`, `duration`, `instruction` song song với `record_id`, `phien_kham_id`, `ngay_ke_don`, `trang_thai_don`, `ghi_chu_dieu_tri`, `ma_thuoc`, `ten_thuoc_bo_sung`, `lieu_dung`, `thoi_gian_dung`, `ma_ke_hoach_dieu_tri`) để cả payload cũ trong `PrescriptionControllerTest` lẫn payload mới từ Mobile đều deserialize sạch sẽ.
  - **Bẫy ràng buộc SQL `ck_ctdt_mot_thuoc` và `ck_ctdt_tan_suat_dung`:** Bảng `chitietdonthuoc` bắt buộc đúng 1 trong 2 cột `ma_thuoc` hoặc `ten_thuoc_bo_sung` khác `NULL`, và `tan_suat_dung` nếu khác `NULL` không được rỗng (`btrim <> ''`). Trên luồng Slide: luôn lưu `medicationId = null`, `additionalMedicationName = medicine_name.trim()`, và chuẩn hóa chuỗi rỗng thành `null` cho `instruction`. Khi đọc ngược đơn thuốc cũ có `ma_thuoc != null` (`ten_thuoc_bo_sung == null`) trên `GET .../medical-record/{id}`, xuất `medicine_name` ưu tiên `additionalMedicationName`, fallback `medication.medicationName` hoặc `medicationId`, và fallback `frequency = ""` nếu bản ghi cũ có `tan_suat_dung == null` (do `prescriptionItemSchema` yêu cầu `frequency: z.string()`).
  - **Bẫy `Prescription.createdAt` (`insertable = false`):** Trong `Prescription.java`, cột `thoi_diem_tao` đặt `insertable = false, updatable = false`, nên ngay sau `prescriptionRepository.save(...)` trong bộ nhớ (hoặc trong unit test Mockito) `prescription.getCreatedAt()` có thể là `null`. Bắt buộc fallback `created_at` sang `OffsetDateTime.now()` (hoặc `prescriptionDate.atStartOfDay().atOffset(ZoneOffset.UTC)`) để thỏa mãn `created_at: z.string()` của Mobile.
  - **Edge cases & Mã lỗi:**
    - `medical_record_id` không tồn tại → `SLIDE_NOT_FOUND` (`"9994"`, `404`).
    - Hồ sơ đã `completed` hoặc `cancelled` khi gọi `POST /api/v1/prescriptions` (luồng Slide) → `SLIDE_CONFLICT` (`"1010"`, `409`).
    - Bác sĩ gọi `POST /api/v1/prescriptions` (luồng Slide) khi hồ sơ chưa được `claim` (`assignedDoctorId == null`) hoặc thuộc bác sĩ khác (`!assignedDoctorId.equals(getCurrentPersonId())`) → `SLIDE_FORBIDDEN` (`"1009"`, `403`).

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `src/main/java/com/example/drmayday/entity/PrescriptionItem.java` | `PrescriptionItem` | Sửa | Thêm `@Column(name = "tan_suat_dung", length = 100) private String frequency;` và `@Column(name = "huong_dan_su_dung") private String instruction;` |
| `src/main/java/com/example/drmayday/features/prescription/dto/CreatePrescriptionRequest.java` | `CreatePrescriptionRequest` | Sửa | Bổ sung các trường tùy chọn chuẩn Slide (`medical_record_id`, `note`) cạnh các trường cũ |
| `src/main/java/com/example/drmayday/features/prescription/dto/PrescriptionItemRequest.java` | `PrescriptionItemRequest` | Sửa | Bổ sung các trường tùy chọn chuẩn Slide (`medicine_name`, `dosage`, `frequency`, `duration`, `instruction`) cạnh các trường cũ |
| `src/main/java/com/example/drmayday/features/prescription/dto/SlidePrescriptionRecordResponse.java` | `SlidePrescriptionRecordResponse`, `SlidePrescriptionItemResponse` | Tạo mới | Khớp `PrescriptionRecord` & `PrescriptionItem` trong `clinical.contract.ts` |
| `src/main/java/com/example/drmayday/features/prescription/controller/PrescriptionController.java` | `PrescriptionController` | Sửa | Phân nhánh payload Slide vs. cũ trên `@PostMapping`, thêm `ROLE_DOCTOR`, mở `@GetMapping("/medical-record/{medical_record_id}")` |
| `src/main/java/com/example/drmayday/features/prescription/service/PrescriptionService.java` | `PrescriptionService`, `PrescriptionServiceImpl` | Sửa | Thêm `createSlidePrescription`, `getSlidePrescriptionsByMedicalRecord`, sửa `getCurrentPersonId()` và gọi `ExamService#ensurePrimaryVisitBridge` |
| `src/test/java/com/example/drmayday/features/prescription/controller/PrescriptionControllerTest.java` | `PrescriptionControllerTest` | Test (sửa) | Giữ xanh toàn bộ test cũ + thêm test `POST /api/v1/prescriptions` payload Slide và `GET .../medical-record/{id}` |
| `src/test/java/com/example/drmayday/features/prescription/service/PrescriptionServiceImplTest.java` | `PrescriptionServiceImplTest` | Test (sửa) | Cập nhật mock `ExamService` (hoặc constructor), kiểm thử `getCurrentPersonId()`, tự gắn `phienkham`, mã lỗi `1009`/`1010`/`9994` |
| `src/main/java/com/example/drmayday/features/medicalrecord/service/ExamService.java` | `ExamService#ensurePrimaryVisitBridge` | Chỉ đọc | Tái sử dụng cầu nối tạo/lấy `phienkham` từ task `06` |

- **State / Type / API / Event contract:**
  - Request `POST /api/v1/prescriptions` (luồng Slide): `{ "medical_record_id": "2", "note": "Uống thuốc đúng giờ, tái khám sau 7 ngày", "items": [{ "medicine_name": "Bilastine 20mg", "dosage": "1 viên", "frequency": "1 lần/ngày", "duration": "14 ngày", "instruction": "Uống trước ăn 1 giờ" }] }`
  - Response `201 Created`: `{ "code": "1001", "message": "Kê đơn thuốc thành công", "data": { "id": "10", "medical_record_id": "2", "note": "...", "created_at": "2026-12-01T04:30:00Z", "items": [{ "id": "1", "medicine_name": "Bilastine 20mg", "dosage": "1 viên", "frequency": "1 lần/ngày", "duration": "14 ngày", "instruction": "Uống trước ăn 1 giờ" }] } }`
  - `GET /api/v1/prescriptions/medical-record/{id}` → `200 OK` `{ "code": "1000", "data": [SlidePrescriptionRecordResponse] }`.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` (mục 4.5), `docs/epic/HANDOFF.md`, `../DrMayDayMobile/src/contracts/clinical.contract.ts`, `../DrMayDayMobile/src/features/clinical/api/clinicalRepository.ts`, `../DrMayDayMobile/src/features/medical-record/api/patientRecordRepository.ts`.
- **Độ tươi ngữ cảnh**: Khảo sát ngày `2026-12-01`; đối chiếu `git diff` sau khi [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) merge vào `main` trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:**
  - [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — Đã mở cột `tan_suat_dung` và `huong_dan_su_dung` trên bảng `chitietdonthuoc`.
  - [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) — Đã cung cấp `MedicalRecord#getAssignedDoctorId` và `ExamService#ensurePrimaryVisitBridge`.
- **Bàn giao cho `blocks`:** Không có (cờ `USE_MOCK.clinical = false` trên Mobile được tắt sau khi cả task `09` này và [./10-lab-request-module.md](./10-lab-request-module.md) ở cùng Wave 4 hoàn tất).
- **Lưu ý chồng lấn (Overlap):** Rời nhau tuyệt đối với [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) và [./10-lab-request-module.md](./10-lab-request-module.md) trong Wave 4; không chạm `ExamServiceImpl.java`, `MedicalRecordRepository.java` hay `sql/init.sql`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Không thay đổi các API ngừng thuốc `/api/v1/prescriptions/stop-instructions` hay `PUT /api/v1/prescriptions/{id}`.
- Không xây dựng API yêu cầu xét nghiệm `/api/v1/lab-requests*` (thuộc [./10-lab-request-module.md](./10-lab-request-module.md)).
- Không chạm vào code `DrMayDayMobile`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `PrescriptionServiceImpl` kiểm tra quyền bệnh nhân bằng `SecurityUtils.getCurrentPersonId()` thay vì `getCurrentUserId()`.
- [ ] `POST /api/v1/prescriptions` chạy đúng cả hai chế độ: gửi `{ medical_record_id, note, items[] }` kiểm tra bác sĩ phụ trách (`"1009"`), trạng thái hồ sơ chưa đóng (`"1010"`), tự gắn `phienkham` mới nhất (hoặc tự tạo qua `ensurePrimaryVisitBridge`), lưu `ten_thuoc_bo_sung` + `tan_suat_dung` + `huong_dan_su_dung`, trả `201 Created` khớp `PrescriptionRecord`; gửi `{ record_id, phien_kham_id, items[] }` giữ nguyên 100% phản hồi cũ.
- [ ] `GET /api/v1/prescriptions/medical-record/{id}` trả `PrescriptionRecord[]` cho `PATIENT` chủ hồ sơ hoặc `DOCTOR`/`ADMIN`.
- [ ] Toàn bộ test cũ trong `PrescriptionControllerTest` & `PrescriptionServiceImplTest` (cập nhật mock nếu tiêm thêm `ExamService` và test trường hợp `userId != personId`) pass 100%.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=PrescriptionControllerTest,PrescriptionServiceImplTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng.

## 7. Điểm mở đầu cho `combo-adjust`

- Đọc `PrescriptionServiceImplTest.java` trước để kiểm tra: (1) có unit test cũ nào đang giả lập `UserPrincipal` với `personId` khác `userId` khi test `checkPatientAccessToRecord` hay không, và (2) cách tiêm `ExamService` vào `PrescriptionServiceImpl` để cập nhật `@Mock` tương ứng ngay từ đầu.
- 2 câu hỏi chốt nhanh ở pha `grilling`:
  1. Nếu hồ sơ đã có nhiều `phienkham` (ví dụ Bác sĩ đã mở phiên khám tái khám thứ 2), `createSlidePrescription` gắn đơn thuốc vào phiên khám có `lan_kham_thu` lớn nhất của hồ sơ đó, và chỉ gọi `ensurePrimaryVisitBridge` khi hồ sơ chưa có phiên khám nào — đúng theo mục 4.5 của `DYNAMIC_RECORD_BRIDGE_SPEC.md`.
  2. Khi `ADMIN` gọi `POST /api/v1/prescriptions` (luồng Slide) trên Mobile/Swagger: chỉ cho phép đúng bác sĩ được phân công (`assignedDoctorId == getCurrentPersonId()`) khớp chặt rule `1009` của `clinicalRepository.ts`.
