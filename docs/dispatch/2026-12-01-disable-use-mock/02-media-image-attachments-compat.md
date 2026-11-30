---
id: "02"
title: "Chuẩn hóa /api/v1/image-attachments, DTO file_url, trần 10MB và cho phép ma_ho_so NULL"
type: task-brief
wave: 1
size: M
status: done
primary_skill: combo-adjust
supporting_skill: none
suggested_branch: feat/media-image-attachments-compat
blocked_by: []
blocks:
  - ./04-template-dynamic-form-and-ddl.md
  - ./08-lesion-three-tier-tracking.md
files_owned:
  - sql/init.sql
  - src/main/java/com/example/drmayday/entity/Attachment.java
  - src/main/java/com/example/drmayday/features/media/controller/AttachmentController.java
  - src/main/java/com/example/drmayday/features/media/controller/ImageAttachmentController.java
  - src/main/java/com/example/drmayday/features/media/dto/ImageAttachmentResponse.java
  - src/main/java/com/example/drmayday/features/media/service/AttachmentService.java
  - src/main/java/com/example/drmayday/features/media/service/StorageService.java
  - src/main/java/com/example/drmayday/features/media/service/impl/AttachmentServiceImpl.java
  - src/main/java/com/example/drmayday/features/media/service/impl/LocalStorageService.java
  - src/test/java/com/example/drmayday/features/media/controller/AttachmentControllerTest.java
  - src/test/java/com/example/drmayday/features/media/controller/ImageAttachmentControllerTest.java
  - src/test/java/com/example/drmayday/features/media/service/AttachmentServiceImplTest.java
  - src/test/java/com/example/drmayday/features/media/service/impl/LocalStorageServiceTest.java
files_additive_hub: []
files_readonly:
  - src/main/java/com/example/drmayday/common/dto/BaseResponse.java
  - src/main/java/com/example/drmayday/common/exception/ErrorCode.java
  - src/main/java/com/example/drmayday/features/media/dto/AttachmentResponse.java
  - src/main/java/com/example/drmayday/features/security/SecurityConfig.java
  - src/main/java/com/example/drmayday/repository/AttachmentRepository.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/resources/application.yml
---

# 02: Chuẩn hóa /api/v1/image-attachments, DTO file_url, trần 10MB và cho phép ma_ho_so NULL

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-adjust`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 1 chạy song song với `01-auth-signup-and-slide-error-codes.md` và `03-epic-dynamic-record-hybrid-bridge.md` — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/media-image-attachments-compat` tách từ `main`**.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `02` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Bổ sung cụm endpoint tương thích chuẩn Slide 8 (`/api/v1/image-attachments/upload`, `GET /api/v1/image-attachments/{id}`, `DELETE /api/v1/image-attachments/{id}` kèm phục vụ nội dung ảnh tĩnh nếu cần) và hỗ trợ upload ảnh bước 1 chưa gắn `medical_record_id` để tắt cờ `USE_MOCK.media` trên `DrMayDayMobile` mà vẫn bảo toàn nguyên vẹn `/api/v1/attachments` cũ.
- **Yêu cầu gốc từ backlog:** Lấy `DrMayDayMobile` (`media.contract.ts`, `mediaRepository.ts`, `ADR-0006`) làm chuẩn tuyệt đối, đối chiếu với `AttachmentController` đã có trên Backend và điều chỉnh bằng `combo-adjust`.

## 2. Hiện trạng & Hành vi mục tiêu

| Khía cạnh | Hành vi cũ (As-Is) | Hành vi mới (To-Be) |
| :--- | :--- | :--- |
| **Route API** | Chỉ có `AttachmentController` tại `/api/v1/attachments` (`POST`, `GET ?record_id=`, `DELETE /{id}`), thiếu hẳn `GET` chi tiết 1 tệp theo `{id}`. | Giữ nguyên `/api/v1/attachments` cho các test cũ; mở thêm `ImageAttachmentController` tại `/api/v1/image-attachments` gồm `POST /upload`, `GET /{id}` và `DELETE /{id}` (cùng endpoint đọc file nhị phân công khai/xác thực nếu chạy local không có MinIO cổng `9000`). |
| **DTO Request & Response** | Nhận `record_id`, `phan_loai_muc_dich`, `mo_ta_tep`; trả `AttachmentResponse` với các khóa tiếng Việt (`duong_dan_url`, `loai_phuong_tien`, `dung_luong_byte`, `thoi_diem_tao`). Mobile ném lỗi ngay vì thiếu `file_url`. | `POST /api/v1/image-attachments/upload` nhận `file` (bắt buộc) cùng các trường tùy chọn `medical_record_id`, `question_id`, `media_type`, `category`, `description`; trả `ImageAttachmentResponse` gồm `id`, `attachment_id`, `file_url`, `media_type`, `category`, `description`, `size_bytes`, `mime_type`, `created_at`. |
| **Giới hạn dung lượng & MIME** | `AttachmentServiceImpl.MAX_FILE_SIZE_BYTES` đang khóa cứng `5MB`, lệch với `10MB` trong `application.yml` và `MEDIA_UPLOAD_CONSTRAINTS` của Mobile (`image/jpeg`, `image/png`, `image/webp`, `image/heic`). | Nâng giới hạn kiểm tra cho luồng Mobile lên **10MB** (`10 * 1024 * 1024` bytes; vượt ngưỡng ném `ErrorCode.FILE_SIZE_EXCEEDS_LIMIT` `"6003"` HTTP `413` → Mobile tự map sang `'1006'`) và kiểm tra định dạng ảnh hợp lệ (`jpeg`, `png`, `webp`, `heic`). |
| **Ràng buộc `ma_ho_so` (Upload 2 bước)** | `sql/init.sql` đặt `tepdinhkem.ma_ho_so BIGINT NOT NULL` và `AttachmentServiceImpl` bắt buộc `record_id` dương. Khi Bệnh nhân điền form mới (`medrec03`), ảnh được tải lên trước khi có `medical_record_id` (`ADR-0006`). | Sửa `tepdinhkem.ma_ho_so` thành nullable trong `sql/init.sql` và `Attachment.java`. Khi `medical_record_id` vắng mặt trên `/api/v1/image-attachments/upload`, lưu `medicalRecordId = null` kèm `accountId` của người tải; khi `GET`/`DELETE /{id}` trên tệp chưa gắn hồ sơ, kiểm tra quyền sở hữu qua `accountId` (hoặc `DOCTOR`/`ADMIN`). |

- **Edge cases & Xử lý lỗi:**
  - Thiếu `file` hoặc `file` rỗng: ném `ErrorCode.IMAGE_FILE_REQUIRED` (`"6001"`, HTTP `400` → Mobile map sang `'1002'`).
  - File vượt quá `10MB`: ném `ErrorCode.FILE_SIZE_EXCEEDS_LIMIT` (`"6003"`, HTTP `413` → Mobile map sang `'1006'`).
  - `GET` hoặc `DELETE` `attachmentId` không tồn tại: ném `ErrorCode.ATTACHMENT_NOT_FOUND` (`"6005"`, HTTP `404` → Mobile map sang `'9994'`).
  - `DELETE` tệp đang được tham chiếu bởi `LesionPhoto` (hoặc `answer_images` sau này): ném `ErrorCode.ATTACHMENT_IN_USE` (`"6007"`, HTTP `409` → Mobile map sang `'1010'`).
  - Bệnh nhân A truy cập hoặc xóa tệp của Bệnh nhân B (qua `medicalRecordId` hoặc `accountId` khi `medicalRecordId == null`): ném `ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA` (`"3106"`, HTTP `403` → Mobile map sang `'1009'`).

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `sql/init.sql` | `CREATE TABLE public.tepdinhkem` | Sửa | Bỏ `NOT NULL` trên cột `ma_ho_so` để hỗ trợ upload ảnh bước 1 trước khi tạo hồ sơ |
| `src/main/java/com/example/drmayday/entity/Attachment.java` | `Attachment#medicalRecordId` | Sửa | Đổi `@Column(name = "ma_ho_so")` thành `nullable = true` |
| `src/main/java/com/example/drmayday/features/media/controller/ImageAttachmentController.java` | `ImageAttachmentController` | Tạo mới | Mở `/api/v1/image-attachments/upload`, `GET /{id}`, `DELETE /{id}` |
| `src/main/java/com/example/drmayday/features/media/dto/ImageAttachmentResponse.java` | `ImageAttachmentResponse` | Tạo mới | DTO chuẩn Slide (`id`, `attachment_id`, `file_url`, `media_type`, `category`, `description`, `size_bytes`, `mime_type`, `created_at`) |
| `src/main/java/com/example/drmayday/features/media/controller/AttachmentController.java` | `AttachmentController` | Sửa | Giữ tương thích ngược cho `/api/v1/attachments` hiện hữu |
| `src/main/java/com/example/drmayday/features/media/service/AttachmentService.java` | `AttachmentService` | Sửa | Bổ sung phương thức upload/get/delete cho `ImageAttachmentResponse` |
| `src/main/java/com/example/drmayday/features/media/service/StorageService.java` | `StorageService` | Sửa | Bổ sung đọc resource hoặc chuẩn hóa URL nếu phục vụ file cục bộ |
| `src/main/java/com/example/drmayday/features/media/service/impl/AttachmentServiceImpl.java` | `AttachmentServiceImpl` | Sửa | Xử lý trần 10MB, MIME check, `medicalRecordId` nullable và kiểm quyền theo `accountId` |
| `src/main/java/com/example/drmayday/features/media/service/impl/LocalStorageService.java` | `LocalStorageService` | Sửa | Đảm bảo `file_url` sinh ra truy xuất được trên thiết bị/emulator khi phát triển |
| `src/test/java/com/example/drmayday/features/media/controller/AttachmentControllerTest.java` | `AttachmentControllerTest` | Test (sửa) | Giữ xanh toàn bộ test `/api/v1/attachments` cũ |
| `src/test/java/com/example/drmayday/features/media/controller/ImageAttachmentControllerTest.java` | `ImageAttachmentControllerTest` | Test (tạo mới) | Kiểm thử `img01` (`POST /upload`), `img03` (`GET /{id}`), `img05` (`DELETE /{id}`) |
| `src/test/java/com/example/drmayday/features/media/service/AttachmentServiceImplTest.java` | `AttachmentServiceImplTest` | Test (sửa) | Kiểm thử upload không có `medical_record_id`, trần 10MB, kiểm quyền `accountId` |
| `src/test/java/com/example/drmayday/features/media/service/impl/LocalStorageServiceTest.java` | `LocalStorageServiceTest` | Test (sửa) | Cập nhật test nếu mở rộng `StorageService` |
| `src/main/java/com/example/drmayday/common/exception/ErrorCode.java` | `ErrorCode` | Chỉ đọc | Dùng sẵn `6001`, `6003`, `6005`, `6007`, `3106` (không sửa file này vì thuộc task `01`) |

- **State / Type / API / Event contract:**
  - `POST /api/v1/image-attachments/upload` (`multipart/form-data`): nhận `file` + tùy chọn `medical_record_id`, `question_id`, `media_type`, `category`, `description` → trả `201 Created` `{ "code": "1001", "message": "Tạo thành công", "data": { "id": "12", "attachment_id": "12", "file_url": "...", "media_type": "IMAGE", "category": "lesion", "description": null, "size_bytes": 204800, "mime_type": "image/jpeg", "created_at": "2026-12-01T03:00:00Z" } }`.
  - `GET /api/v1/image-attachments/{id}` → trả `200 OK` `{ "code": "1000", "data": { "id": "12", "file_url": "...", ... } }`.
  - `DELETE /api/v1/image-attachments/{id}` → trả `200 OK` `{ "code": "1000", "message": "Xóa tệp đính kèm thành công" }`.
- **Tài liệu nền cần tuân thủ:** `../DrMayDayMobile/src/contracts/media.contract.ts`, `../DrMayDayMobile/src/features/media/api/mediaRepository.ts`, `../DrMayDayMobile/docs/adr/0006-two-step-media-upload-and-ai-fallback.md`.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:** Không có — sẵn sàng chạy ngay ở Wave 1.
- **Bàn giao cho `blocks`:**
  - [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — Cung cấp `Attachment` nullable `ma_ho_so` và `ImageAttachmentResponse` chuẩn để `POST /api/v1/answer-images` (`ansimg01`) nhúng trực tiếp object `attachment` vào phản hồi.
  - [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) — Cung cấp `attachment.id` và `attachment.file_url` cho `LesionPhoto` (`lphoto01/02`).
- **Lưu ý chồng lấn (Overlap):** Task `02` là task duy nhất được phép sửa `sql/init.sql` trong Wave 1; không sửa `ErrorCode.java` (đang do [./01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md) sở hữu) và không sửa `SecurityConfig.java`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Chưa xây bảng hay API `answer_images` (`ansimg01/03/04` — thuộc [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) ở Wave 2).
- Chưa xây API `lesion-photos` (`lphoto01..04` — thuộc [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) ở Wave 4).
- Không sửa code `DrMayDayMobile`.
- Không mở rộng refactor ngoài vùng `files_owned`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `POST /api/v1/image-attachments/upload` hoạt động thành công cả khi có và không có `medical_record_id`, trả đầy đủ `id` và `file_url` khớp `normalizeMediaAttachment` của Mobile.
- [ ] `GET /api/v1/image-attachments/{id}` và `DELETE /api/v1/image-attachments/{id}` kiểm tra đúng quyền truy cập của bệnh nhân sở hữu và bác sĩ/admin.
- [ ] Trần dung lượng trên `/api/v1/image-attachments/upload` đạt đúng `10MB` (trả HTTP `413` khi vượt `10MB`), trong khi các test cũ của `/api/v1/attachments` (nếu kiểm tra hành vi cũ hoặc dùng chung trần mới) được đối chiếu rõ ràng và toàn bộ suite test pass.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=AttachmentControllerTest,ImageAttachmentControllerTest,AttachmentServiceImplTest,LocalStorageServiceTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng.

## 7. Điểm mở đầu cho `combo-adjust`

- Kiểm tra `AttachmentServiceImplTest.java` và `AttachmentControllerTest.java` để xem có test nào đang assert cứng trần `5MB` hoặc `record_id` bắt buộc trên `/api/v1/attachments` hay không: nếu `/api/v1/attachments` có test ràng buộc `record_id` bắt buộc và `5MB`, hãy giữ nguyên rule đó cho các hàm phục vụ `/api/v1/attachments` cũ và áp dụng rule `10MB` + `medical_record_id` tùy chọn cho các hàm phục vụ `/api/v1/image-attachments` mới để không làm hỏng bất kỳ test hiện hữu nào.
- Chốt cách cấu hình/sinh `file_url` trong `LocalStorageService` khi chạy môi trường dev cục bộ (ví dụ mặc định `url-prefix` hoặc cách phục vụ file đã lưu mà không cần đụng `SecurityConfig.java` nếu endpoint tải ảnh dùng JWT hoặc cấu hình sẵn).
