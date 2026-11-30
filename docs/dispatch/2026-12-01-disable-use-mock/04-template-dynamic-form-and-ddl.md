---
id: "04"
title: "Xây mới module Dynamic Form 4 tầng, liên kết ảnh 2 pha và áp gói DDL tổng"
type: task-brief
wave: 2
size: M
status: pending
primary_skill: combo-feature
supporting_skill: none
suggested_branch: feat/template-dynamic-form
blocked_by:
  - ./02-media-image-attachments-compat.md
  - ./03-epic-dynamic-record-hybrid-bridge.md
blocks:
  - ./06-medical-record-and-doctor-case-bridge.md
  - ./07-uas7-slide-routes-and-dto.md
  - ./08-lesion-three-tier-tracking.md
  - ./09-prescription-slide-adapter.md
  - ./10-lab-request-module.md
files_owned:
  - sql/init.sql
  - src/main/java/com/example/drmayday/features/admin/config/DatabaseSeeder.java
  - src/main/java/com/example/drmayday/entity/FormTemplate.java
  - src/main/java/com/example/drmayday/entity/FormSection.java
  - src/main/java/com/example/drmayday/entity/FormQuestion.java
  - src/main/java/com/example/drmayday/entity/FormQuestionOption.java
  - src/main/java/com/example/drmayday/entity/AnswerImage.java
  - src/main/java/com/example/drmayday/repository/FormTemplateRepository.java
  - src/main/java/com/example/drmayday/repository/FormSectionRepository.java
  - src/main/java/com/example/drmayday/repository/FormQuestionRepository.java
  - src/main/java/com/example/drmayday/repository/FormQuestionOptionRepository.java
  - src/main/java/com/example/drmayday/repository/AnswerImageRepository.java
  - src/main/java/com/example/drmayday/features/template/controller/TemplateController.java
  - src/main/java/com/example/drmayday/features/template/controller/AnswerImageController.java
  - src/main/java/com/example/drmayday/features/template/dto/TemplateResponse.java
  - src/main/java/com/example/drmayday/features/template/dto/TemplateSectionResponse.java
  - src/main/java/com/example/drmayday/features/template/dto/TemplateQuestionResponse.java
  - src/main/java/com/example/drmayday/features/template/dto/TemplateOptionResponse.java
  - src/main/java/com/example/drmayday/features/template/dto/LinkAnswerImageRequest.java
  - src/main/java/com/example/drmayday/features/template/dto/AnswerImageLinkResponse.java
  - src/main/java/com/example/drmayday/features/template/service/TemplateService.java
  - src/main/java/com/example/drmayday/features/template/service/AnswerImageService.java
  - src/main/java/com/example/drmayday/features/template/service/impl/TemplateServiceImpl.java
  - src/main/java/com/example/drmayday/features/template/service/impl/AnswerImageServiceImpl.java
  - src/test/java/com/example/drmayday/features/template/controller/TemplateControllerTest.java
  - src/test/java/com/example/drmayday/features/template/controller/AnswerImageControllerTest.java
  - src/test/java/com/example/drmayday/features/template/service/impl/TemplateServiceImplTest.java
  - src/test/java/com/example/drmayday/features/template/service/impl/AnswerImageServiceImplTest.java
files_additive_hub: []
files_readonly:
  - GLOSSARY.md
  - docs/adr/0001-hybrid-dynamic-record-bridge.md
  - docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md
  - docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql
  - docs/epic/HANDOFF.md
  - src/main/java/com/example/drmayday/common/dto/BaseResponse.java
  - src/main/java/com/example/drmayday/common/exception/ErrorCode.java
  - src/main/java/com/example/drmayday/common/security/SecurityUtils.java
  - src/main/java/com/example/drmayday/entity/Attachment.java
  - src/main/java/com/example/drmayday/entity/MedicalRecord.java
  - src/main/java/com/example/drmayday/repository/AttachmentRepository.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/java/com/example/drmayday/features/media/dto/ImageAttachmentResponse.java
  - src/main/java/com/example/drmayday/features/media/service/AttachmentService.java
  - src/main/java/com/example/drmayday/features/media/service/StorageService.java
---

# 04: Xây mới module Dynamic Form 4 tầng, liên kết ảnh 2 pha và áp gói DDL tổng

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-feature`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 2 chạy song song với [./05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md) — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/template-dynamic-form` tách từ `main`** *(các mục `blocked_by` ở Wave 1 đã merge trên `main`)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `04` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Tích hợp một lần duy nhất toàn bộ gói DDL tương thích Mobile (`CONSOLIDATED_MOBILE_COMPAT_DDL.sql`) vào `sql/init.sql` (kèm seed biểu mẫu động trong `DatabaseSeeder`), đồng thời xây dựng hoàn chỉnh cụm API đọc biểu mẫu động 4 tầng (`Template → Template Section → Template Question → Template Option`) và quản lý `Answer Image Link` 2 pha (`tmpl02`, `tmpl03`, `sec01`, `ques01`, `ansimg01`, `ansimg03`, `ansimg04`) để tắt cờ `USE_MOCK.template = false` trên `DrMayDayMobile`.
- **Yêu cầu gốc từ backlog:** Xây mới module Dynamic Form 4 tầng (`/api/v1/templates*`, `/api/v1/sections/:id/questions`, `/api/v1/answer-images*`) và áp gói DDL tổng từ Epic `03`.

## 2. Hiện trạng & Hành vi mục tiêu

- **Hiện trạng (As-Is):**
  - `sql/init.sql` đã mở nullable cho `tepdinhkem.ma_ho_so` (từ task `02`), nhưng chưa có các bảng cấu hình biểu mẫu động (`form_templates`, `form_sections`, `form_questions`, `form_question_options`, `classify_questions*`), bảng câu trả lời (`medical_record_answers`), bảng `answer_images`, các cột mở rộng của `hosobenhan`/`nhatkyuashangngay`/`dottonthuongda`/`vitritonthuong`/`anhchuptonthuong`/`chitietdonthuoc`, hay các bảng `lab_requests*`, `device_tokens`, `notifications`.
  - Backend chưa có bất kỳ Entity/Repository/Controller nào phục vụ `/api/v1/templates*`, `/api/v1/sections/{id}/questions`, hay `/api/v1/answer-images*`.
- **Mục tiêu (To-Be):**
  1. **Tích hợp gói DDL tổng & Seed Dev:** Chèn nguyên vẹn nội dung `docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql` vào cuối `sql/init.sql` **ngay trước dòng `COMMIT;`** (dòng 1807 hiện tại). Trong `DatabaseSeeder.java`, bổ sung bước khởi tạo idempotent bằng `JdbcTemplate` sẵn có (không đổi constructor `DatabaseSeeder` nếu không cần) để đảm bảo 2 mẫu `'tmpl-urticaria-v1'` (`MAN`), `'tmpl-urticaria-acute-v1'` (`CAP`) và câu hỏi phân loại `'cq-1'`, `'cq-2'` luôn tồn tại kể cả trên DB dev đã chạy trước đó.
  2. **API Đọc Biểu mẫu động 4 tầng (`TemplateController` — yêu cầu xác thực JWT):**
     - `GET /api/v1/templates` (`tmpl02`): trả danh sách `TemplateResponse[]` đang hoạt động (`dang_hoat_dong = TRUE`), lồng đủ 4 tầng `sections -> questions -> options` sắp xếp tăng dần theo `thu_tu` (`order`).
     - `GET /api/v1/templates/{id}` (`tmpl03`): trả `TemplateResponse` 4 tầng; không tìm thấy → ném `ErrorCode.SLIDE_NOT_FOUND` (`"9994"`, HTTP `404`).
     - `GET /api/v1/templates/{id}/sections` (`sec01`): trả `TemplateSectionResponse[]` (kèm `questions -> options`); template không tồn tại → `"9994"` (`404`).
     - `GET /api/v1/sections/{id}/questions` (`ques01`): trả `TemplateQuestionResponse[]` (kèm `options`); section không tồn tại → `"9994"` (`404`).
  3. **API Liên kết Ảnh Câu trả lời 2 pha (`AnswerImageController`):**
     - `POST /api/v1/answer-images` (`ansimg01`): nhận `{ medical_record_id?, question_id, option_value?, attachment_id }` → trả `201 Created` (`code = "1001"`) chứa `AnswerImageLinkResponse`.
     - `GET /api/v1/answer-images` (`ansimg03`): lọc theo `medical_record_id` (tùy chọn) và `question_id` (tùy chọn); khi vắng `medical_record_id`, chỉ trả các liên kết nháp `ma_ho_so IS NULL` của `SecurityUtils.getCurrentUserId()`.
     - `DELETE /api/v1/answer-images/{id}` (`ansimg04`): kiểm tra quyền sở hữu (chủ hồ sơ / chủ `ma_tai_khoan` nháp hoặc bác sĩ/admin hợp lệ), chỉ xóa bản ghi trong `answer_images` mà **tuyệt đối không xóa** bản ghi hay file vật lý trong `tepdinhkem`.
- **Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ (từ `HANDOFF.md` & `templateRepository.ts`):**
  - **Khóa Zod `Template` 4 tầng:**
    - `Template`: `{ id, name, description, version, is_active, sections[] }`.
    - `TemplateSection`: `{ id, template_id, title, description, filled_by: 'patient'|'doctor'|'patdoc', order, is_required, questions[] }`.
    - `TemplateQuestion`: `{ id, section_id, question_text, question_type: 'text'|'number'|'date'|'radio'|'checkbox'|'image_upload', allow_image, is_required, order, placeholder, help_text, parent_question_id, show_if_answer, condition_rules, max_images, options[] }`. Lưu ý cột JSONB `show_if_answer` trên PostgreSQL lưu chuỗi JSON hoặc mảng chuỗi JSON (ví dụ `'"yes"'` hoặc `'["a","b"]'`) — khi trả ra JSON phải deserialize thành `String` hoặc `List<String>` thực sự (hoặc `null`), **không** trả chuỗi bọc nháy kép thừa `"\"yes\""`.
    - `TemplateOption`: `{ id, option_value, option_label, trigger_image_upload, order }`.
  - **Bẫy 2 pha trên `POST /api/v1/answer-images` & Khóa Zod `@JsonInclude(NON_NULL)` cực kỳ quan trọng:**
    - Trên `QuestionItem.tsx` của Mobile, người dùng gọi `POST /api/v1/answer-images` ngay trong lúc điền phiếu mới khi `medical_record_id` còn `undefined` (`null` ở Backend).
    - Trong `templateRepository.ts` (dòng 119), `answerImageLinkSchema` định nghĩa `medical_record_id: idSchema.optional()` (**KHÔNG có `.nullable()`**!). Nếu Backend serialize `"medical_record_id": null` khi `ma_ho_so == null`, Zod sẽ ném lỗi validation ngay lập tức. Bắt buộc gắn `@JsonInclude(JsonInclude.Include.NON_NULL)` lên `AnswerImageLinkResponse` (hoặc trường `medicalRecordId`) để khi `ma_ho_so == null` thì khóa `medical_record_id` được **lược bỏ khỏi JSON**, còn khi có hồ sơ thì xuất chuỗi ID.
    - `AnswerImageLinkResponse` bắt buộc có đủ: `{ id, medical_record_id? (bỏ qua nếu null), question_id, option_value, attachment_id, attachment: { id, file_url, media_type, category, description, size_bytes, mime_type, created_at }, created_at }` (ISO-8601 string). Tái sử dụng `AttachmentService#getImageAttachment` hoặc `StorageService#resolvePublicUrl` để dựng object `attachment` có `file_url` hợp lệ.
  - **Bẫy kiểm trần `max_images` → `"1008"` (`HTTP 400`):**
    - Nếu `form_questions.cho_phep_anh == false` (và không có option nào `kich_hoat_tai_anh == true`): từ chối bằng `INVALID_PARAMETER_VALUE` (`"2003"`, `400`).
    - Nếu `so_anh_toi_da != null`: đếm số dòng hiện có theo `(ma_ho_so, question_id)` (khi `medical_record_id != null`) hoặc theo `(ma_tai_khoan = getCurrentUserId(), question_id) WHERE ma_ho_so IS NULL` (khi `medical_record_id == null`). Nếu `currentCount >= so_anh_toi_da` → bắt buộc ném `ErrorCode.SLIDE_ATTACHMENT_LIMIT` (`"1008"`, HTTP `400`).
  - **Edge cases & Mã lỗi phân quyền/trạng thái:**
    - `question_id` hoặc `attachment_id` (hoặc `medical_record_id` khi truyền lên) không tồn tại → `SLIDE_NOT_FOUND` (`"9994"`, `404`).
    - Khi `medical_record_id != null`: nếu hồ sơ ở trạng thái `'completed'` hoặc `'cancelled'` → ném `SLIDE_CONFLICT` (`"1010"`, `409`); nếu `PATIENT` không phải chủ hồ sơ (`record.patientId != SecurityUtils.getCurrentPersonId()`) → ném `SLIDE_FORBIDDEN` (`"1009"`, `403`).
    - Khi `medical_record_id == null`: nếu `PATIENT` gắn `attachment` nháp của tài khoản khác (`attachment.accountId != getCurrentUserId()`) → ném `SLIDE_FORBIDDEN` (`"1009"`, `403`).

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `sql/init.sql` | Schema PostgreSQL tổng | Sửa | Chèn trọn bộ `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` ngay trước `COMMIT;` cuối file |
| `src/main/java/com/example/drmayday/features/admin/config/DatabaseSeeder.java` | `DatabaseSeeder` | Sửa | Bổ sung seed idempotent cho `form_templates*` và `classify_questions*` qua `JdbcTemplate` |
| `src/main/java/com/example/drmayday/entity/FormTemplate.java` | `FormTemplate` (`form_templates`) | Tạo mới | Khóa chính `String templateId`, `medicalRecordType` (`CAP`/`MAN`), `active` |
| `src/main/java/com/example/drmayday/entity/FormSection.java` | `FormSection` (`form_sections`) | Tạo mới | Khóa chính `String sectionId`, `filledBy` (`patient`/`doctor`/`patdoc`), `displayOrder` |
| `src/main/java/com/example/drmayday/entity/FormQuestion.java` | `FormQuestion` (`form_questions`) | Tạo mới | Khóa chính `String questionId`, `showIfAnswer`, `conditionRules`, `maxImages` |
| `src/main/java/com/example/drmayday/entity/FormQuestionOption.java` | `FormQuestionOption` (`form_question_options`) | Tạo mới | Khóa chính `String optionId`, `optionValue`, `optionLabel`, `triggerImageUpload` |
| `src/main/java/com/example/drmayday/entity/AnswerImage.java` | `AnswerImage` (`answer_images`) | Tạo mới | `answerImageId`, `medicalRecordId` (nullable), `accountId`, `questionId`, `optionValue`, `attachmentId`, `createdAt` |
| `src/main/java/com/example/drmayday/repository/FormTemplateRepository.java` | `FormTemplateRepository` | Tạo mới | Tra cứu theo `activeTrue` và `templateId` |
| `src/main/java/com/example/drmayday/repository/FormSectionRepository.java` | `FormSectionRepository` | Tạo mới | `findByTemplateIdOrderByDisplayOrderAsc`, `findByTemplateIdInOrderByDisplayOrderAsc` |
| `src/main/java/com/example/drmayday/repository/FormQuestionRepository.java` | `FormQuestionRepository` | Tạo mới | `findBySectionIdOrderByDisplayOrderAsc`, `findBySectionIdInOrderByDisplayOrderAsc` |
| `src/main/java/com/example/drmayday/repository/FormQuestionOptionRepository.java` | `FormQuestionOptionRepository` | Tạo mới | `findByQuestionIdInOrderByDisplayOrderAsc` |
| `src/main/java/com/example/drmayday/repository/AnswerImageRepository.java` | `AnswerImageRepository` | Tạo mới | Cung cấp đủ query đếm/lọc cho cả `04` và seam quy thuộc nháp của `06` (`findByAccountIdAndMedicalRecordIdIsNull`, `findByMedicalRecordIdOrderByCreatedAtAsc`, v.v.) |
| `src/main/java/com/example/drmayday/features/template/controller/TemplateController.java` | `TemplateController` | Tạo mới | Mở `/api/v1/templates`, `/api/v1/templates/{id}`, `/api/v1/templates/{id}/sections`, `/api/v1/sections/{id}/questions` |
| `src/main/java/com/example/drmayday/features/template/controller/AnswerImageController.java` | `AnswerImageController` | Tạo mới | Mở `POST /api/v1/answer-images`, `GET /api/v1/answer-images`, `DELETE /api/v1/answer-images/{id}` |
| `src/main/java/com/example/drmayday/features/template/dto/TemplateResponse.java` | `TemplateResponse` (+ Section/Question/Option DTOs) | Tạo mới | Khớp `templateSchema` của Mobile (`TemplateSectionResponse`, `TemplateQuestionResponse`, `TemplateOptionResponse`) |
| `src/main/java/com/example/drmayday/features/template/dto/AnswerImageLinkResponse.java` | `AnswerImageLinkResponse`, `LinkAnswerImageRequest` | Tạo mới | Bắt buộc `@JsonInclude(NON_NULL)` cho `medical_record_id` |
| `src/main/java/com/example/drmayday/features/template/service/TemplateService.java` | `TemplateService`, `TemplateServiceImpl` | Tạo mới | Lộ hàm dựng `TemplateResponse` 4 tầng để Ticket `06` gọi lại khi trả `MedicalRecordDetail` |
| `src/main/java/com/example/drmayday/features/template/service/AnswerImageService.java` | `AnswerImageService`, `AnswerImageServiceImpl` | Tạo mới | Xử lý liên kết/gỡ ảnh 2 pha, kiểm trần `max_images` (`"1008"`) |
| `src/test/java/com/example/drmayday/features/template/controller/TemplateControllerTest.java` | `TemplateControllerTest`, `AnswerImageControllerTest` | Test (tạo mới) | Kiểm thử HTTP contract, JSON snake_case, `@JsonInclude(NON_NULL)` khi `medical_record_id == null`, mã lỗi `1008`/`1009`/`1010`/`9994` |
| `src/test/java/com/example/drmayday/features/template/service/impl/TemplateServiceImplTest.java` | `TemplateServiceImplTest`, `AnswerImageServiceImplTest` | Test (tạo mới) | Kiểm thử dựng cây 4 tầng không N+1, parse `show_if_answer`/`condition_rules`, giới hạn `max_images` cả 2 pha |
| `src/main/java/com/example/drmayday/features/media/service/AttachmentService.java` | `AttachmentService` | Chỉ đọc | Tái sử dụng logic ánh xạ `ImageAttachmentResponse` từ Wave 1 |

- **State / Type / API / Event contract:**
  - `TemplateService` cần công khai chữ ký `TemplateResponse getTemplateById(String templateId)` để [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) nhúng `template` vào `MedicalRecordDetail` mà không cần sửa lại package `features/template`.
  - `AnswerImageRepository` cần định nghĩa sẵn `List<AnswerImage> findByAccountIdAndMedicalRecordIdIsNull(Long accountId)` và `List<AnswerImage> findByMedicalRecordIdOrderByAnswerImageIdAsc(Long medicalRecordId)` để Ticket `06` chỉ đọc và gọi trực tiếp.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` (mục 4.1), `docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql`, `docs/epic/HANDOFF.md`, `../DrMayDayMobile/src/features/dynamic-form/api/templateRepository.ts`.
- **Độ tươi ngữ cảnh**: Khảo sát ngày `2026-12-01` sau khi Wave 1 (`01`, `02`, `03`) đã merge vào `main`; đối chiếu `git diff` trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:**
  - [./02-media-image-attachments-compat.md](./02-media-image-attachments-compat.md) *(đã merge)* — Đã mở `tepdinhkem.ma_ho_so` nullable và cung cấp `ImageAttachmentResponse` (`file_url`).
  - [./03-epic-dynamic-record-hybrid-bridge.md](./03-epic-dynamic-record-hybrid-bridge.md) *(đã merge)* — Đã chốt toàn bộ `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` và hợp đồng `DYNAMIC_RECORD_BRIDGE_SPEC.md`.
- **Bàn giao cho `blocks`:**
  - [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) — Bàn giao schema DB tổng, các Entity/Repository của `FormTemplate*` + `AnswerImage`, và `TemplateService#getTemplateById`.
  - [./07-uas7-slide-routes-and-dto.md](./07-uas7-slide-routes-and-dto.md) — Bàn giao cột `nhatkyuashangngay.ghi_chu` và `thoi_diem_tao` trong `sql/init.sql`.
  - [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) — Bàn giao thay đổi DDL của `dottonthuongda`, `vitritonthuong`, `anhchuptonthuong` trong `sql/init.sql`.
  - [./09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) — Bàn giao cột `tan_suat_dung` và `huong_dan_su_dung` của `chitietdonthuoc` trong `sql/init.sql`.
  - [./10-lab-request-module.md](./10-lab-request-module.md) — Bàn giao bảng `lab_requests`, `lab_request_items` (cùng `device_tokens`, `notifications` cho Wave 5) trong `sql/init.sql`.
- **Lưu ý chồng lấn (Overlap):** Task `04` độc quyền sửa `sql/init.sql` và `DatabaseSeeder.java` ở Wave 2; hoàn toàn rời nhau với [./05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md) (`PatientRepository` + `features/doctor/**`). Các nhánh Wave 3–5 tuyệt đối không sửa lại `sql/init.sql`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Chưa xây Entity/Repository/API cho `classify_questions*` hay `medical_record_answers` và chưa mở rộng `MedicalRecord.java` (thuộc [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) ở Wave 3).
- Không sửa `AttachmentServiceImpl.java` hay `SecurityConfig.java`.
- Không chạm vào code `DrMayDayMobile`.
- Không mở rộng refactor ngoài vùng `files_owned`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `sql/init.sql` tích hợp trọn vẹn `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` ngay trước `COMMIT;`, giữ cú pháp PostgreSQL 16 hợp lệ (có sẵn seed `'tmpl-urticaria-v1'` loại `MAN`, `'tmpl-urticaria-acute-v1'` loại `CAP`, và `'cq-1'`, `'cq-2'`).
- [ ] `GET /api/v1/templates`, `GET /api/v1/templates/{id}`, `GET /api/v1/templates/{id}/sections`, `GET /api/v1/sections/{id}/questions` trả đúng cây 4 tầng theo thứ tự `order`, parse đúng JSONB `show_if_answer`/`condition_rules`, trả `"9994"` (`404`) khi ID không tồn tại.
- [ ] `POST /api/v1/answer-images` hoạt động cả khi `medical_record_id` là `null` (lược bỏ khóa `medical_record_id` khỏi JSON nhờ `@JsonInclude(NON_NULL)`) lẫn khi đã có hồ sơ; chặn vượt `max_images` bằng `"1008"` (`400`); `GET /api/v1/answer-images` và `DELETE /api/v1/answer-images/{id}` hoạt động đúng mà không xóa `tepdinhkem`.
- [ ] Toàn bộ test mới của module `template` và suite test hiện hữu của repo pass 100%.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=TemplateControllerTest,AnswerImageControllerTest,TemplateServiceImplTest,AnswerImageServiceImplTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng (sau khi merge lên `main`, có thể bật `USE_MOCK.template = false` trên Mobile để kiểm tra tải biểu mẫu động và đính kèm ảnh bước 2).

## 7. Điểm mở đầu cho `combo-feature`

- Đọc kỹ `docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql` và `../DrMayDayMobile/src/features/dynamic-form/api/templateRepository.ts` trước khi thiết kế Entity/DTO để khớp từng kiểu dữ liệu (`show_if_answer` lưu JSONB nhưng trả ra `String` hoặc `List<String>`).
- 3 điểm cần rà nhanh ở pha `grilling` trước khi vào `tdd`:
  1. Xử lý chống trùng khi client gọi `POST /api/v1/answer-images` 2 lần cho cùng `(attachment_id, question_id)` trong cùng phiên nháp hoặc cùng hồ sơ: trả idempotent liên kết đã có hay báo xung đột `"1010"`? (Gợi ý: nếu đã tồn tại cùng `(question_id, attachment_id)` của cùng chủ sở hữu/hồ sơ thì trả lại bản ghi hiện có hoặc chặn trước khi tính trần `max_images`).
  2. Cách map cột `show_if_answer` và `condition_rules` (`JSONB` trên PostgreSQL) trong JPA Entity `FormQuestion` sao cho vừa chạy mượt trên PostgreSQL thật vừa dễ khởi tạo trong unit test Mockito (ví dụ lưu `String` + `@JdbcTypeCode(SqlTypes.JSON)` hoặc parse bằng Jackson `ObjectMapper` ở tầng mapper).
  3. Seam kiểm thử ưu tiên: `@WebMvcTest` cho `TemplateControllerTest` & `AnswerImageControllerTest` (assert rõ trường hợp `medical_record_id` vắng mặt trong JSON khi `null`) và `@ExtendWith(MockitoExtension.class)` cho 2 service impl.
