---
id: "11"
title: "Xây mới module thông báo, thiết bị FCM và listener kết quả xét nghiệm"
type: task-brief
wave: 5
size: M
status: pending
primary_skill: combo-feature
supporting_skill: none
suggested_branch: feat/notifications-fcm-inbox
blocked_by:
  - ./10-lab-request-module.md
blocks: []
files_owned:
  - pom.xml
  - src/main/resources/application.yml
  - src/main/java/com/example/drmayday/entity/DeviceToken.java
  - src/main/java/com/example/drmayday/entity/Notification.java
  - src/main/java/com/example/drmayday/repository/DeviceTokenRepository.java
  - src/main/java/com/example/drmayday/repository/NotificationRepository.java
  - src/main/java/com/example/drmayday/features/notification/controller/DeviceTokenController.java
  - src/main/java/com/example/drmayday/features/notification/controller/NotificationController.java
  - src/main/java/com/example/drmayday/features/notification/dto/DeviceTokenRequest.java
  - src/main/java/com/example/drmayday/features/notification/dto/DeviceTokenResponse.java
  - src/main/java/com/example/drmayday/features/notification/dto/NotificationItemResponse.java
  - src/main/java/com/example/drmayday/features/notification/dto/NotificationPageResponse.java
  - src/main/java/com/example/drmayday/features/notification/service/NotificationService.java
  - src/main/java/com/example/drmayday/features/notification/service/PushNotificationSender.java
  - src/main/java/com/example/drmayday/features/notification/service/impl/NotificationServiceImpl.java
  - src/main/java/com/example/drmayday/features/notification/service/impl/LoggingPushNotificationSender.java
  - src/main/java/com/example/drmayday/features/notification/listener/LabResultNotificationListener.java
  - src/test/java/com/example/drmayday/features/notification/controller/DeviceTokenControllerTest.java
  - src/test/java/com/example/drmayday/features/notification/controller/NotificationControllerTest.java
  - src/test/java/com/example/drmayday/features/notification/service/impl/NotificationServiceImplTest.java
  - src/test/java/com/example/drmayday/features/notification/listener/LabResultNotificationListenerTest.java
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
  - src/main/java/com/example/drmayday/entity/UserAccount.java
  - src/main/java/com/example/drmayday/repository/UserAccountRepository.java
  - src/main/java/com/example/drmayday/features/labrequest/event/LabResultRecordedEvent.java
---

# 11: Xây mới module thông báo, thiết bị FCM và listener kết quả xét nghiệm

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-feature`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** Làm việc trên nhánh `feat/notifications-fcm-inbox` tách từ `main` *(chỉ chạy sau khi [./10-lab-request-module.md](./10-lab-request-module.md) đã merge vào `main`; Wave 5 chỉ có duy nhất 1 brief sửa repo)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra trước khi thực hiện.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `11` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Xây dựng hoàn chỉnh module đăng ký `Device Token` (`POST /api/v1/device-tokens` — `token01`) và hộp thư `Notification` (`GET /api/v1/notifications`, `PUT /api/v1/notifications/{id}/read`, `DELETE /api/v1/notifications/{id}` — `notif01`, `notif02`, `notif04`), kèm listener lắng nghe `LabResultRecordedEvent` tự động tạo thông báo `lab_result` chuẩn deep-link và gửi qua port FCM có fallback no-op an toàn để tắt cờ cuối cùng `USE_MOCK.notifications = false` trên `DrMayDayMobile`.
- **Yêu cầu gốc từ backlog:** Xây mới module Thông báo & FCM Token theo `notification.contract.ts`, `notificationRepository.ts` và `deepLinkRouter.ts` của Mobile, nối vào trigger kết quả xét nghiệm từ Wave 4.

## 2. Hiện trạng & Hành vi mục tiêu

- **Hiện trạng (As-Is):**
  - Hai bảng `device_tokens` và `notifications` đã được định nghĩa sẵn trong `sql/init.sql` (từ gói DDL tổng ở Wave 2) và `LabResultRecordedEvent` đã được phát từ `LabRequestServiceImpl` (Wave 4), nhưng Backend chưa có Entity, Repository, Controller, Service hay Listener cho `/api/v1/device-tokens` và `/api/v1/notifications*`.
- **Mục tiêu (To-Be):**
  1. **Đăng ký Thiết bị Nhận Push (`DeviceTokenController` — `token01`):**
     - `POST /api/v1/device-tokens` (`@PreAuthorize("isAuthenticated()")`): nhận `{ fcm_token, device_type }` (`device_type` bắt buộc thuộc `'android' | 'ios'`, `fcm_token` không rỗng) → upsert idempotent theo khóa `(ma_tai_khoan = SecurityUtils.getCurrentUserId(), fcm_token)` (cập nhật `device_type` và `thoi_diem_cap_nhat` nếu đã tồn tại), trả `{ "fcm_token": "...", "device_type": "android" }`.
  2. **Quản lý Hộp thư Thông báo (`NotificationController` — `notif01`, `notif02`, `notif04`):**
     - `GET /api/v1/notifications` (`@PreAuthorize("isAuthenticated()")`): nhận `page` (mặc định `1`), `limit` (mặc định `20`) → trả phân trang `{ items, page, limit, total_records, total_pages }` của `SecurityUtils.getCurrentUserId()` sắp xếp mới nhất trước (`thoi_diem_tao DESC, ma_thong_bao DESC`).
     - `PUT /api/v1/notifications/{id}/read`: kiểm tra tồn tại (`"9994"` `404`) và thuộc `SecurityUtils.getCurrentUserId()` (của tài khoản khác → `"1009"` `403`), cập nhật `da_doc = true`, trả `NotificationItemResponse`.
     - `DELETE /api/v1/notifications/{id}`: kiểm tra tồn tại (`"9994"` `404`) và thuộc `SecurityUtils.getCurrentUserId()` (`"1009"` `403`), xóa bản ghi thông báo, trả `200 OK` `BaseResponse.ok()`.
  3. **Trigger Kết quả Xét nghiệm & Port FCM (`LabResultNotificationListener` + `PushNotificationSender`):**
     - Lắng nghe `LabResultRecordedEvent(medicalRecordId, patientPersonId, labRequestItemId, testName, resultValue)`: tra `UserAccountRepository#findByPerson_PersonId(patientPersonId)`.
     - Nếu bệnh nhân có tài khoản đăng nhập (`taikhoan`), lưu bản ghi `notifications` cho `account.getAccountId()` với `loai_thong_bao = "lab_result"` và `reference_id = "patient_lab:" + medicalRecordId`, sau đó lấy danh sách `fcm_token` của tài khoản đó trong `device_tokens` chuyển qua `PushNotificationSender` (mặc định dùng `LoggingPushNotificationSender` không ném ngoại lệ làm rollback giao dịch lưu kết quả xét nghiệm).
- **Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ (từ `HANDOFF.md`, `notificationRepository.ts` & `deepLinkRouter.ts`):**
  - **Khóa Zod `NotificationItem`:** `{ id, title, body, type: 'appointment'|'lab_result'|'general', reference_id, is_read, created_at }` (`created_at` chuỗi ISO-8601; `is_read` boolean; phân trang `{ items, page, limit, total_records, total_pages }`).
  - **Bẫy Deep-link sống còn (`deepLinkRouter.ts` dòng 50 & 89–100):**
    - Trên `DrMayDayMobile`, `deepLinkRouter.ts` kiểm tra tiền tố `PATIENT_ONLY_PREFIXES = ['patient_lab:', ...]` để xác thực vai trò `PATIENT`, sau đó cắt phần sau dấu `:` truyền thẳng vào `{ medicalRecordId: cleanId }` của màn hình `PatientLabResult`!
    - Vì vậy khi nhận `LabResultRecordedEvent`, thông báo tạo ra **bắt buộc** đặt `type = "lab_result"` và **`reference_id = "patient_lab:" + medicalRecordId`** (**tuyệt đối không** đặt `labRequestId` hay `labRequestItemId`, nếu đặt nhầm màn hình Mobile sẽ điều hướng sai ID hồ sơ bệnh án và báo `9994`).
  - **Bẫy hệ quy chiếu định danh `taikhoan` vs `nguoi`:**
    - Khác với `hosobenhan` dùng `getCurrentPersonId()`, cả hai bảng `device_tokens` và `notifications` có khóa ngoại trực tiếp tới `taikhoan(ma_tai_khoan)` → trên `DeviceTokenController` và `NotificationController` **bắt buộc dùng `SecurityUtils.getCurrentUserId()`**.
    - Ngược lại, trong `LabResultRecordedEvent`, trường `patientPersonId` là `benhnhan.ma_benh_nhan` (`= nguoi.ma_nguoi`) → bắt buộc chuyển đổi sang `ma_tai_khoan` thông qua `UserAccountRepository#findByPerson_PersonId(patientPersonId)`. Nếu bệnh nhân được Bác sĩ tạo tại quầy (chưa tự đăng ký `taikhoan`), bỏ qua êm ái (no-op, không ném lỗi).

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `pom.xml` | Cấu hình phụ thuộc Maven | Sửa | Tùy chọn: ưu tiên giữ nhẹ không thêm SDK nặng nếu chỉ cần port `PushNotificationSender` + `RestClient` sẵn có; chỉ thêm dependency nếu cấu hình FCM Admin thật |
| `src/main/resources/application.yml` | Thuộc tính `app.fcm.*` | Sửa | Khai báo cờ cấu hình mặc định an toàn (`app.fcm.enabled: false`) |
| `src/main/java/com/example/drmayday/entity/DeviceToken.java` | `DeviceToken` (`device_tokens`) | Tạo mới | `deviceTokenId`, `accountId`, `fcmToken`, `deviceType`, `createdAt`, `updatedAt` |
| `src/main/java/com/example/drmayday/entity/Notification.java` | `Notification` (`notifications`) | Tạo mới | `notificationId`, `accountId`, `title`, `body`, `notificationType`, `referenceId`, `isRead`, `createdAt`, `updatedAt` |
| `src/main/java/com/example/drmayday/repository/DeviceTokenRepository.java` | `DeviceTokenRepository` | Tạo mới | `findByAccountIdAndFcmToken`, `findByAccountId` |
| `src/main/java/com/example/drmayday/repository/NotificationRepository.java` | `NotificationRepository` | Tạo mới | `findByAccountIdOrderByCreatedAtDescNotificationIdDesc(Long, Pageable)` |
| `src/main/java/com/example/drmayday/features/notification/controller/DeviceTokenController.java` | `DeviceTokenController` | Tạo mới | Mở `POST /api/v1/device-tokens` (`token01`) |
| `src/main/java/com/example/drmayday/features/notification/controller/NotificationController.java` | `NotificationController` | Tạo mới | Mở `GET /api/v1/notifications`, `PUT /api/v1/notifications/{id}/read`, `DELETE /api/v1/notifications/{id}` |
| `src/main/java/com/example/drmayday/features/notification/dto/NotificationItemResponse.java` | Bộ DTO `DeviceToken*` & `Notification*` | Tạo mới | Khớp `notificationRepository.ts` |
| `src/main/java/com/example/drmayday/features/notification/service/PushNotificationSender.java` | `PushNotificationSender`, `LoggingPushNotificationSender` | Tạo mới | Port gửi push tách biệt hạ tầng; mặc định log an toàn không cần mạng ngoài |
| `src/main/java/com/example/drmayday/features/notification/service/NotificationService.java` | `NotificationService`, `NotificationServiceImpl` | Tạo mới | Upsert token, phân trang/đọc/xóa thông báo, hàm nội bộ tạo thông báo và kích hoạt push |
| `src/main/java/com/example/drmayday/features/notification/listener/LabResultNotificationListener.java` | `LabResultNotificationListener` | Tạo mới | Lắng nghe `LabResultRecordedEvent`, tạo thông báo `type = 'lab_result'`, `reference_id = 'patient_lab:' + medicalRecordId` |
| `src/test/java/com/example/drmayday/features/notification/controller/NotificationControllerTest.java` | `DeviceTokenControllerTest`, `NotificationControllerTest`, `NotificationServiceImplTest`, `LabResultNotificationListenerTest` | Test (tạo mới) | Kiểm thử đầy đủ `token01`, `notif01/02/04`, phân quyền `1009`/`9994`, định dạng `'patient_lab:' + medicalRecordId` và bệnh nhân chưa có `taikhoan` |
| `src/main/java/com/example/drmayday/repository/UserAccountRepository.java` | `UserAccountRepository#findByPerson_PersonId` | Chỉ đọc | Tái sử dụng phương thức đã thêm ở task `06` |
| `src/main/java/com/example/drmayday/features/labrequest/event/LabResultRecordedEvent.java` | `LabResultRecordedEvent` | Chỉ đọc | Nhận sự kiện từ task `10` |

- **State / Type / API / Event contract:**
  - `POST /api/v1/device-tokens` (`{ "fcm_token": "tok_abc", "device_type": "android" }`) → `200 OK` / `201 Created` `{ "code": "1000", "data": { "fcm_token": "tok_abc", "device_type": "android" } }`.
  - `GET /api/v1/notifications?page=1&limit=20` → `200 OK` `{ "code": "1000", "data": { "items": [NotificationItemResponse], "page": 1, "limit": 20, "total_records": 1, "total_pages": 1 } }`.
  - `PUT /api/v1/notifications/{id}/read` → `200 OK` `{ "code": "1000", "data": NotificationItemResponse }`.
  - `DELETE /api/v1/notifications/{id}` → `200 OK` `{ "code": "1000", "message": "Thành công" }`.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` (mục 4.6), `docs/epic/HANDOFF.md`, `../DrMayDayMobile/src/contracts/notification.contract.ts`, `../DrMayDayMobile/src/features/notifications/api/notificationRepository.ts`, `../DrMayDayMobile/src/features/notifications/services/deepLinkRouter.ts`.
- **Độ tươi ngữ cảnh**: Khảo sát ngày `2026-12-01`; đối chiếu `git diff` sau khi [./10-lab-request-module.md](./10-lab-request-module.md) merge vào `main` trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:**
  - [./10-lab-request-module.md](./10-lab-request-module.md) — Cung cấp `LabResultRecordedEvent(medicalRecordId, patientPersonId, labRequestItemId, testName, resultValue)` (cùng `UserAccountRepository#findByPerson_PersonId` từ [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) và bảng `device_tokens`/`notifications` từ [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md)).
- **Bàn giao cho `blocks`:** Không có — đây là mảnh ghép cuối cùng trong chuỗi 5 Wave tắt cờ `USE_MOCK` trên `DrMayDayBackend`.
- **Lưu ý chồng lấn (Overlap):** Đứng một mình ở Wave 5 nên không có nguy cơ chồng lấn song song; vẫn giữ nguyên tắc không sửa `sql/init.sql` hay `LabRequestServiceImpl.java`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Không triển khai API `user_notification_settings` (`USE_MOCK.notificationSettings` đã được hoãn chính thức trong `00-INDEX.md` do Mobile lưu cục bộ vào MMKV và có 0 caller gọi mạng).
- Không bắt buộc cấu hình chứng chỉ Firebase thật trong repo (mặc định chạy qua `LoggingPushNotificationSender` an toàn).
- Không chạm vào code `DrMayDayMobile`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `POST /api/v1/device-tokens` lưu/cập nhật idempotent theo `(ma_tai_khoan, fcm_token)` với `device_type IN ('android', 'ios')` (bắt cả race condition trên `uq_device_tokens_account_token`), từ chối `device_type` sai bằng `"2003"` (`400`) và trả `{ fcm_token, device_type }`.
- [ ] `GET /api/v1/notifications` trả phân trang `{ items, page, limit, total_records, total_pages }` của tài khoản hiện tại; `PUT /api/v1/notifications/{id}/read` và `DELETE /api/v1/notifications/{id}` trả `"9994"` (`404`) khi không tồn tại và `"1009"` (`403`) khi khác chủ tài khoản.
- [ ] Khi nhận `LabResultRecordedEvent`, nếu bệnh nhân có `taikhoan`, hệ thống tự tạo thông báo mang `type = "lab_result"` và `reference_id = "patient_lab:" + medicalRecordId` khớp tuyệt đối `deepLinkRouter.ts`, đồng thời gọi `PushNotificationSender` (lỗi gửi push nếu có được bắt log an toàn, không làm gãy lưu kết quả xét nghiệm).
- [ ] Toàn bộ test mới và toàn bộ suite test toàn repo pass 100%.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=DeviceTokenControllerTest,NotificationControllerTest,NotificationServiceImplTest,LabResultNotificationListenerTest

# Full verification của repo
.\mvnw.cmd test
.\mvnw.cmd package -DskipTests
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng (sau khi merge lên `main`, tắt cờ `USE_MOCK.notifications = false` trên Mobile để hoàn tất toàn bộ lộ trình Backend).

## 7. Điểm mở đầu cho `combo-feature`

- Ưu tiên giữ `pom.xml` gọn nhẹ (không cần kéo `firebase-admin` nặng hàng chục MB nếu chưa có yêu cầu khóa dịch vụ thật; chỉ cần định nghĩa interface `PushNotificationSender` + `LoggingPushNotificationSender` mặc định để sẵn sàng cắm adapter HTTP v1 FCM bất cứ lúc nào).
- 2 điểm cần rà ở pha `grilling`:
  1. Chọn `@EventListener` đồng bộ trong cùng transaction (bọc `try/catch` quanh bước gửi push mạng ngoài) hay `@TransactionalEventListener(phase = AFTER_COMMIT)` kèm `@Transactional(propagation = REQUIRES_NEW)`: dùng `@EventListener` lưu dòng `notifications` ngay trong transaction (và bọc `try/catch` riêng cho `pushNotificationSender.send(...)`) vừa đơn giản, vừa đảm bảo hộp thư in-app luôn nhất quán ngay khi API `PUT .../result` trả về!
  2. Định dạng tiêu đề/nội dung thông báo tiếng Việt rõ ràng, ví dụ `title = "Đã có kết quả xét nghiệm mới"`, `body = "Xét nghiệm " + testName + " đã có kết quả: " + resultValue`.
