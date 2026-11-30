---
id: "10"
title: "Xây mới module yêu cầu xét nghiệm LabRequest và phát seam sự kiện kết quả"
type: task-brief
wave: 4
size: M
status: pending
primary_skill: combo-feature
supporting_skill: none
suggested_branch: feat/lab-request-module
blocked_by:
  - ./04-template-dynamic-form-and-ddl.md
  - ./06-medical-record-and-doctor-case-bridge.md
blocks:
  - ./11-notifications-and-device-tokens.md
files_owned:
  - src/main/java/com/example/drmayday/entity/LabRequest.java
  - src/main/java/com/example/drmayday/entity/LabRequestItem.java
  - src/main/java/com/example/drmayday/repository/LabRequestRepository.java
  - src/main/java/com/example/drmayday/repository/LabRequestItemRepository.java
  - src/main/java/com/example/drmayday/features/labrequest/controller/LabRequestController.java
  - src/main/java/com/example/drmayday/features/labrequest/dto/CreateLabRequestPayload.java
  - src/main/java/com/example/drmayday/features/labrequest/dto/LabRequestItemInputDto.java
  - src/main/java/com/example/drmayday/features/labrequest/dto/UpdateLabResultRequest.java
  - src/main/java/com/example/drmayday/features/labrequest/dto/LabRequestItemResultResponse.java
  - src/main/java/com/example/drmayday/features/labrequest/dto/LabRequestRecordResponse.java
  - src/main/java/com/example/drmayday/features/labrequest/event/LabResultRecordedEvent.java
  - src/main/java/com/example/drmayday/features/labrequest/service/LabRequestService.java
  - src/main/java/com/example/drmayday/features/labrequest/service/impl/LabRequestServiceImpl.java
  - src/main/java/com/example/drmayday/features/lab/service/impl/LabResultServiceImpl.java
  - src/test/java/com/example/drmayday/features/labrequest/controller/LabRequestControllerTest.java
  - src/test/java/com/example/drmayday/features/labrequest/service/impl/LabRequestServiceImplTest.java
  - src/test/java/com/example/drmayday/features/lab/service/LabResultServiceImplTest.java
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
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/java/com/example/drmayday/features/lab/controller/LabResultController.java
  - src/test/java/com/example/drmayday/features/lab/controller/LabResultControllerTest.java
---

# 10: Xây mới module yêu cầu xét nghiệm LabRequest và phát seam sự kiện kết quả

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-feature`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 4 chạy song song với [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) và [./09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/lab-request-module` tách từ `main`** *(chỉ chạy sau khi [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) đã merge vào `main`)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `10` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Xây dựng module `LabRequest` độc lập (`/api/v1/lab-requests`, `GET /api/v1/lab-requests/medical-record/{id}`, `PUT /api/v1/lab-requests/items/{id}/result`) trên 2 bảng `lab_requests` và `lab_request_items` kèm phát sự kiện nội bộ `LabResultRecordedEvent` khi có kết quả xét nghiệm mới (đồng thời sửa lỗi lệch `getCurrentPersonId()` trong `LabResultServiceImpl`), hoàn tất nửa còn lại để tắt cờ `USE_MOCK.clinical = false` trên `DrMayDayMobile` mà giữ nguyên 100% `LabResultController` bảng cứng.
- **Yêu cầu gốc từ backlog:** Xây mới `LabRequestController` tách biệt `LabResultController` theo `clinical.contract.ts` và `clinicalRepository.ts` của Mobile, mở sẵn seam sự kiện cho module Thông báo ở Wave 5.

## 2. Hiện trạng & Hành vi mục tiêu

- **Hiện trạng (As-Is):**
  - Backend hiện chỉ có `LabResultController` (`/api/v1/lab-results`) thao tác trên 3 bảng cột định lượng cứng (`ketquacanlamsang`, `ketquacanlamsangcap`, `ketquacanlamsangman`) gắn với `phienkham`, không thể lưu danh sách hạng mục chỉ định xét nghiệm tự do (`test_name`, `description`, `result_value`, `result_note`) của Mobile.
  - Bảng `lab_requests` và `lab_request_items` đã được định nghĩa trong `sql/init.sql` (từ task `04` ở Wave 2), nhưng chưa có Entity, Repository, Controller, Service hay sự kiện domain nào.
  - Ngoài ra `LabResultServiceImpl#checkPatientAccessToRecord` (dòng 256) đang so nhầm `record.getPatientId()` với `SecurityUtils.getCurrentUserId()` thay vì `getCurrentPersonId()`.
- **Mục tiêu (To-Be):**
  1. **Tạo mới package `features/labrequest` & Entity/Repository:**
     - `POST /api/v1/lab-requests` (`lab01` — `@PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")`): nhận `{ medical_record_id, note?, items: [{ test_name, description? }] }` → kiểm tra tồn tại hồ sơ (`"9994"` `404`), kiểm tra bác sĩ hiện tại là `assigned_doctor_id` của hồ sơ (`"1009"` `403`), kiểm tra hồ sơ chưa kết thúc (`"1010"` `409`), kiểm tra `items` không rỗng và `test_name` không trống (`"2001"`/`"2003"` `400`), lưu `lab_requests` + `lab_request_items`, trả `201 Created` `LabRequestRecordResponse`.
     - `GET /api/v1/lab-requests/medical-record/{medical_record_id}` (`lab02` — `@PreAuthorize("isAuthenticated()")`): kiểm tra tồn tại hồ sơ (`"9994"` `404`), cho phép `PATIENT`/`BENH_NHAN` sở hữu (`record.getPatientId().equals(getCurrentPersonId())`, sai → `"1009"` `403`) hoặc `DOCTOR`/`BAC_SI`/`ADMIN`, trả `LabRequestRecordResponse[]` mới nhất trước (các `items[]` sắp xếp theo `ma_hang_muc_xn ASC`).
     - `PUT /api/v1/lab-requests/items/{item_id}/result` (`@PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")`): nhận `{ result_value, result_note? }` → kiểm tra tồn tại hạng mục (`"9994"` `404`), kiểm tra hồ sơ cha chưa kết thúc (`"1010"` `409`), kiểm tra đúng bác sĩ phụ trách của hồ sơ cha (`"1009"` `403`), kiểm tra `result_value` không rỗng, cập nhật `gia_tri_ket_qua = result_value`, `ghi_chu_ket_qua = result_note`, `ma_bac_si_ket_luan = getCurrentPersonId()`, `thoi_diem_co_ket_qua = OffsetDateTime.now()`, trả `200 OK` `LabRequestItemResultResponse`, và **phát `LabResultRecordedEvent` qua `ApplicationEventPublisher`**.
  2. **Sửa lỗi kiểm quyền `LabResultServiceImpl`:** Đổi dòng `SecurityUtils.getCurrentUserId()` trong `LabResultServiceImpl#checkPatientAccessToRecord` sang `SecurityUtils.getCurrentPersonId()` (kiểm cả `PATIENT` lẫn `BENH_NHAN`), giữ nguyên mã lỗi `"3106"` của endpoint cũ để bảo toàn 100% test hiện hữu.
- **Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ (từ `HANDOFF.md`, `clinicalRepository.ts` & `patientRecordRepository.ts`):**
  - **Khóa Zod `LabRequestRecord` & `LabRequestItemResult`:**
    - `LabRequestRecord`: `{ id, medical_record_id, note, created_at, items: LabRequestItemResult[] }` (`created_at` bắt buộc là chuỗi ISO-8601 không `null`).
    - `LabRequestItemResult`: `{ id, test_name, description, result_id, result_value, result_note, updated_at }`.
    - **Quy tắc sinh `result_id`:** Khi `gia_tri_ket_qua != null` (đã nhập kết quả), xuất `result_id = "lab-res-" + item.getLabRequestItemId()`; khi chưa có kết quả (`gia_tri_ket_qua == null`), xuất `result_id = null`.
    - **Khóa `updated_at` trên `LabRequestItemResult`:** Trong `clinicalRepository.ts` (dòng 51) và `patientRecordRepository.ts` (dòng 121), `updated_at` là `z.string().optional()` (**không có `.nullable()`**!). Hãy đặt `@JsonInclude(JsonInclude.Include.NON_NULL)` trên `updatedAt` (hoặc xuất chuỗi ISO-8601 từ `COALESCE(thoi_diem_co_ket_qua, thoi_diem_cap_nhat, thoi_diem_tao)`), tuyệt đối không xuất `"updated_at": null`.
  - **Khóa chữ ký Seam `LabResultRecordedEvent` sang Wave 5:**
    - Định nghĩa record bất biến `public record LabResultRecordedEvent(Long medicalRecordId, Long patientPersonId, Long labRequestItemId, String testName, String resultValue) {}` tại `com.example.drmayday.features.labrequest.event.LabResultRecordedEvent` để [./11-notifications-and-device-tokens.md](./11-notifications-and-device-tokens.md) ở Wave 5 chỉ việc đặt `@EventListener` / `@TransactionalEventListener` mà không cần sửa lại `LabRequestServiceImpl`.

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `src/main/java/com/example/drmayday/entity/LabRequest.java` | `LabRequest` (`lab_requests`) | Tạo mới | `labRequestId`, `medicalRecordId`, `orderingDoctorId`, `note`, `createdAt`, `updatedAt` |
| `src/main/java/com/example/drmayday/entity/LabRequestItem.java` | `LabRequestItem` (`lab_request_items`) | Tạo mới | `labRequestItemId`, `labRequestId`, `testName`, `description`, `resultValue`, `resultNote`, `concludingDoctorId`, `resultAt`, `createdAt`, `updatedAt` |
| `src/main/java/com/example/drmayday/repository/LabRequestRepository.java` | `LabRequestRepository` | Tạo mới | `findByMedicalRecordIdOrderByCreatedAtDescLabRequestIdDesc` |
| `src/main/java/com/example/drmayday/repository/LabRequestItemRepository.java` | `LabRequestItemRepository` | Tạo mới | `findByLabRequestIdInOrderByLabRequestItemIdAsc` |
| `src/main/java/com/example/drmayday/features/labrequest/event/LabResultRecordedEvent.java` | `LabResultRecordedEvent` | Tạo mới | Seam sự kiện truyền `medicalRecordId`, `patientPersonId`, `labRequestItemId`, `testName`, `resultValue` sang task `11` |
| `src/main/java/com/example/drmayday/features/labrequest/controller/LabRequestController.java` | `LabRequestController` | Tạo mới | Mở `POST /api/v1/lab-requests`, `GET /api/v1/lab-requests/medical-record/{id}`, `PUT /api/v1/lab-requests/items/{id}/result` |
| `src/main/java/com/example/drmayday/features/labrequest/dto/LabRequestRecordResponse.java` | Các DTO `LabRequest*` & `UpdateLabResultRequest` | Tạo mới | Khớp `clinical.contract.ts`, gắn `@JsonInclude(NON_NULL)` trên `updatedAt` |
| `src/main/java/com/example/drmayday/features/labrequest/service/LabRequestService.java` | `LabRequestService`, `LabRequestServiceImpl` | Tạo mới | Xử lý nghiệp vụ phiếu XN, kiểm quyền bác sĩ phụ trách/chủ hồ sơ, phát `LabResultRecordedEvent` |
| `src/main/java/com/example/drmayday/features/lab/service/impl/LabResultServiceImpl.java` | `LabResultServiceImpl#checkPatientAccessToRecord` | Sửa | Đổi `getCurrentUserId()` thành `getCurrentPersonId()` |
| `src/test/java/com/example/drmayday/features/labrequest/controller/LabRequestControllerTest.java` | `LabRequestControllerTest`, `LabRequestServiceImplTest` | Test (tạo mới) | Kiểm thử HTTP contract, mã lỗi `1009`/`1010`/`9994`, sinh `result_id`, phát `LabResultRecordedEvent` |
| `src/test/java/com/example/drmayday/features/lab/service/LabResultServiceImplTest.java` | `LabResultServiceImplTest` | Test (sửa) | Bổ sung/đảm bảo test kiểm quyền `personId != userId` và giữ xanh 100% test cũ |
| `src/main/java/com/example/drmayday/features/lab/controller/LabResultController.java` | `LabResultController` | Chỉ đọc | Không đụng tới `/api/v1/lab-results` |

- **State / Type / API / Event contract:**
  - `POST /api/v1/lab-requests` → `201 Created` `{ "code": "1001", "data": LabRequestRecordResponse }`.
  - `GET /api/v1/lab-requests/medical-record/{id}` → `200 OK` `{ "code": "1000", "data": [LabRequestRecordResponse] }`.
  - `PUT /api/v1/lab-requests/items/{id}/result` → `200 OK` `{ "code": "1000", "data": LabRequestItemResultResponse }` + publish `LabResultRecordedEvent`.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` (mục 4.5), `docs/epic/HANDOFF.md`, `../DrMayDayMobile/src/contracts/clinical.contract.ts`, `../DrMayDayMobile/src/features/clinical/api/clinicalRepository.ts`.
- **Độ tươi ngữ cảnh**: Khảo sát ngày `2026-12-01`; đối chiếu `git diff` sau khi [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) merge vào `main` trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:**
  - [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — Bảng `lab_requests` và `lab_request_items` đã có sẵn trong `sql/init.sql`.
  - [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) — `MedicalRecord#getAssignedDoctorId` và chuẩn mã lỗi `403 → "1009"`.
- **Bàn giao cho `blocks`:**
  - [./11-notifications-and-device-tokens.md](./11-notifications-and-device-tokens.md) — Bàn giao record sự kiện `LabResultRecordedEvent(medicalRecordId, patientPersonId, labRequestItemId, testName, resultValue)` để Wave 5 lắng nghe tạo thông báo `lab_result` chuẩn deep-link.
- **Lưu ý chồng lấn (Overlap):** Rời nhau hoàn toàn với [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) và [./09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) trong Wave 4; không sửa `sql/init.sql` hay `MedicalRecordRepository.java`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Chưa tạo bảng/entity/listener `notifications` (thuộc [./11-notifications-and-device-tokens.md](./11-notifications-and-device-tokens.md) ở Wave 5; trong Wave 4 sự kiện `LabResultRecordedEvent` được phát qua `ApplicationEventPublisher` và hoạt động an toàn ngay cả khi chưa có listener nào đăng ký).
- Không sửa `LabResultController.java` hoặc logic lưu kết quả cận lâm sàng cột cứng.
- Không chạm vào code `DrMayDayMobile`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `POST /api/v1/lab-requests` kiểm tra đúng bác sĩ phụ trách (`"1009"` `403`) và hồ sơ chưa đóng (`"1010"` `409`), lưu phiếu cùng danh sách hạng mục và trả `201 Created` khớp `LabRequestRecord`.
- [ ] `GET /api/v1/lab-requests/medical-record/{id}` cho phép `PATIENT` chủ hồ sơ (`getCurrentPersonId()`) hoặc `DOCTOR`/`ADMIN` xem danh sách phiếu và kết quả từng hạng mục.
- [ ] `PUT /api/v1/lab-requests/items/{id}/result` lưu `result_value`, `result_note`, sinh `result_id = "lab-res-" + id`, trả `updated_at` chuỗi ISO-8601 và phát `LabResultRecordedEvent` mang đúng `medicalRecordId` và `patientPersonId` (trả `"9994"` khi sai ID hạng mục, `"1009"` khi sai bác sĩ phụ trách, `"1010"` khi ca đã đóng).
- [ ] `LabResultServiceImpl` dùng `getCurrentPersonId()` và toàn bộ `LabResultControllerTest`, `LabResultServiceImplTest` cùng test mới pass 100%.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=LabRequestControllerTest,LabRequestServiceImplTest,LabResultControllerTest,LabResultServiceImplTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng (sau khi merge toàn bộ Wave 4 `08`, `09`, `10`, tắt cờ `USE_MOCK.clinical = false` và `USE_MOCK.lesion = false`).

## 7. Điểm mở đầu cho `combo-feature`

- Kiểm tra nhanh `UpdateLabResultRequest` so với `clinicalRepository.ts` (dòng 190–196): URL mang `{id}` của `lab_request_item_id`, body gửi `{ result_value, result_note }`; đồng thời cho phép nhận trường tùy chọn `lab_request_item_id` trong body (bỏ qua hoặc đối chiếu khớp path variable) phòng trường hợp client/Swagger gửi nguyên `LabResultUpdatePayload` để không bị Jackson 3 từ chối `UnrecognizedPropertyException`.
- 2 điểm cần rà ở pha `grilling`:
  1. Cho phép Bác sĩ phụ trách cập nhật lại kết quả xét nghiệm nhiều lần khi hồ sơ còn `in_progress` (idempotent overwrite `result_value`/`result_note` và phát lại `LabResultRecordedEvent`), chỉ chặn bằng `"1010"` khi hồ sơ đã `completed`/`cancelled`.
  2. Seam kiểm thử: dùng `ArgumentCaptor<LabResultRecordedEvent>` trên `ApplicationEventPublisher` trong `LabRequestServiceImplTest` để chứng minh sự kiện được phát với đúng `medicalRecordId` và `patientPersonId`.
