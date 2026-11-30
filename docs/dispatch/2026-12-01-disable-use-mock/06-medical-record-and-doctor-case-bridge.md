---
id: "06"
title: "Thi công cầu nối bệnh án động, điều phối ca khám Bác sĩ và chuẩn hóa 403 sang 1009"
type: task-brief
wave: 3
size: L
status: pending
primary_skill: combo-feature
supporting_skill: none
suggested_branch: feat/medical-record-dynamic-bridge
blocked_by:
  - ./01-auth-signup-and-slide-error-codes.md
  - ./03-epic-dynamic-record-hybrid-bridge.md
  - ./04-template-dynamic-form-and-ddl.md
blocks:
  - ./08-lesion-three-tier-tracking.md
  - ./09-prescription-slide-adapter.md
  - ./10-lab-request-module.md
files_owned:
  - src/main/java/com/example/drmayday/features/security/SecurityConfig.java
  - src/main/java/com/example/drmayday/common/exception/GlobalExceptionHandler.java
  - src/main/java/com/example/drmayday/entity/MedicalRecord.java
  - src/main/java/com/example/drmayday/entity/ClassifyQuestion.java
  - src/main/java/com/example/drmayday/entity/ClassifyQuestionOption.java
  - src/main/java/com/example/drmayday/entity/MedicalRecordAnswer.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/java/com/example/drmayday/repository/MedicalVisitRepository.java
  - src/main/java/com/example/drmayday/repository/UserAccountRepository.java
  - src/main/java/com/example/drmayday/repository/ClassifyQuestionRepository.java
  - src/main/java/com/example/drmayday/repository/ClassifyQuestionOptionRepository.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordAnswerRepository.java
  - src/main/java/com/example/drmayday/features/medicalrecord/controller/MedicalRecordController.java
  - src/main/java/com/example/drmayday/features/medicalrecord/service/MedicalRecordService.java
  - src/main/java/com/example/drmayday/features/medicalrecord/service/impl/MedicalRecordServiceImpl.java
  - src/main/java/com/example/drmayday/features/medicalrecord/service/ExamService.java
  - src/main/java/com/example/drmayday/features/medicalrecord/service/impl/ExamServiceImpl.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/ClassifyQuestionResponse.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/ClassifyTemplateRequest.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/ClassifyTemplateResponse.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/SlideCreateMedicalRecordRequest.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/SlideUpsertAnswersRequest.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/SlideCloseMedicalRecordRequest.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/SlideMedicalRecordSummaryResponse.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/SlideMedicalRecordDetailResponse.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/SlideMedicalRecordAnswerResponse.java
  - src/main/java/com/example/drmayday/features/medicalrecord/dto/SlidePaginatedResponse.java
  - src/test/java/com/example/drmayday/common/exception/GlobalExceptionHandlerTest.java
  - src/test/java/com/example/drmayday/features/medicalrecord/controller/MedicalRecordControllerTest.java
  - src/test/java/com/example/drmayday/features/medicalrecord/service/MedicalRecordServiceImplTest.java
  - src/test/java/com/example/drmayday/features/medicalrecord/service/ExamServiceImplTest.java
files_additive_hub: []
files_readonly:
  - GLOSSARY.md
  - docs/adr/0001-hybrid-dynamic-record-bridge.md
  - docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md
  - docs/epic/HANDOFF.md
  - sql/init.sql
  - src/main/java/com/example/drmayday/common/exception/ErrorCode.java
  - src/main/java/com/example/drmayday/common/security/SecurityUtils.java
  - src/main/java/com/example/drmayday/entity/AcuteUrticariaRecord.java
  - src/main/java/com/example/drmayday/entity/ChronicUrticariaRecord.java
  - src/main/java/com/example/drmayday/entity/MedicalVisit.java
  - src/main/java/com/example/drmayday/entity/AcuteVisit.java
  - src/main/java/com/example/drmayday/entity/ChronicVisit.java
  - src/main/java/com/example/drmayday/entity/Attachment.java
  - src/main/java/com/example/drmayday/entity/FormTemplate.java
  - src/main/java/com/example/drmayday/entity/FormSection.java
  - src/main/java/com/example/drmayday/entity/FormQuestion.java
  - src/main/java/com/example/drmayday/entity/AnswerImage.java
  - src/main/java/com/example/drmayday/repository/AcuteVisitRepository.java
  - src/main/java/com/example/drmayday/repository/ChronicVisitRepository.java
  - src/main/java/com/example/drmayday/repository/AttachmentRepository.java
  - src/main/java/com/example/drmayday/repository/FormTemplateRepository.java
  - src/main/java/com/example/drmayday/repository/FormSectionRepository.java
  - src/main/java/com/example/drmayday/repository/FormQuestionRepository.java
  - src/main/java/com/example/drmayday/repository/AnswerImageRepository.java
  - src/main/java/com/example/drmayday/features/template/service/TemplateService.java
  - src/main/java/com/example/drmayday/features/medicalrecord/controller/PatientMedicalRecordController.java
---

# 06: Thi công cầu nối bệnh án động, điều phối ca khám Bác sĩ và chuẩn hóa 403 sang 1009

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-feature`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 3 chạy song song với [./07-uas7-slide-routes-and-dto.md](./07-uas7-slide-routes-and-dto.md) — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/medical-record-dynamic-bridge` tách từ `main`** *(chỉ chạy sau khi [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) đã merge vào `main`)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `06` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Hoàn thiện trọn vẹn luồng phân loại, tạo mới, tra cứu, cập nhật câu trả lời bệnh án động của Bệnh nhân và điều phối hàng đợi `claim`/`close` ca khám của Bác sĩ trên `/api/v1/medical-records*` (`medrec01..08`, `medrec10`, `medrec11`, `medrec13`), tự động sinh cầu nối `CAP`/`MAN` + `phienkham` (kèm subtype), ánh xạ 2 chiều `assigned_doctor_id` và chuẩn hóa HTTP `403 → "1009"` để tắt đồng thời 2 cờ `USE_MOCK.medicalRecord = false` và `USE_MOCK.doctor = false` (kết hợp với [./05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md)).
- **Yêu cầu gốc từ backlog:** Thi công Bridge Bệnh án động và Điều phối ca khám Bác sĩ theo thiết kế đã khóa tại `ADR-0001` và `DYNAMIC_RECORD_BRIDGE_SPEC.md` mà không làm gãy các endpoint chuyên khoa (`/api/v1/patients/{id}/medical-records*`, `/api/v1/exams*`).

## 2. Hiện trạng & Hành vi mục tiêu

- **Hiện trạng (As-Is):**
  - `MedicalRecord.java` chưa ánh xạ 6 cột mở rộng (`template_id`, `ma_bac_si_phu_trach`, `dan_do`, `thoi_diem_tao`, `thoi_diem_cap_nhat`, `thoi_diem_hoan_tat`).
  - `MedicalRecordController` mới có `GET /api/v1/medical-records` (trả `content/number/size/totalElements`, ép `Long.parseLong(patient_id)`), `GET /api/v1/medical-records/{id}` (trả `{ record, diagnosis, selfHistory... }`), `PUT/DELETE /{id}` và `/self-history`; thiếu toàn bộ `classify-questions`, `classify`, `POST /medical-records`, `GET /my-records`, `GET /{id}/summary`, `PUT /{id}/answers`, `POST /{id}/claim`, `POST /{id}/close`.
  - `ExamServiceImpl#createExam` hiện mới lưu `phienkham` mà chưa chèn dòng con `phienkhamcap`/`phienkhamman` (dễ vi phạm khóa ngoại 2 chiều `DEFERRABLE` khi commit trên PostgreSQL 16).
  - `SecurityConfig.customAccessDeniedHandler` và `GlobalExceptionHandler.handleAccessDeniedException` đang trả cứng `ErrorCode.ADMIN_ROLE_REQUIRED` (`"3102"`), bị `errorCodes.ts` của Mobile ánh xạ nhầm sang `'1010'` thay vì `'1009'`.
- **Mục tiêu (To-Be):**
  1. **Phân loại & Khởi tạo Bệnh án động (`medrec01`, `medrec02`, `medrec03`):**
     - `GET /api/v1/medical-records/classify-questions` (`medrec01`): trả mảng `ClassifyQuestionResponse[]` đang hoạt động kèm `options[]` (`id`, `option_value`, `option_label`, `template_id`).
     - `POST /api/v1/medical-records/classify` (`medrec02`): nhận `{ answers: [{ question_id, option_id?, option_value? }] }`, chọn option khớp có `uu_tien_phan_loai` cao nhất (ví dụ `acute_lt_6w` ưu tiên `10` → `'tmpl-urticaria-acute-v1'`, `chronic_gte_6w` → `'tmpl-urticaria-v1'`, fallback `default_template_id`) và trả `{ template_id, template_name, reason }`.
     - `POST /api/v1/medical-records` (`medrec03`): nhận `{ template_id, status?, answers[], patient_id? }` → kiểm tra template đang hoạt động (`"9994"` `404`), chặn nếu bệnh nhân đã có `Active Medical Record` (`status NOT IN ('completed', 'cancelled')` → `"1010"` `409`), lưu `hosobenhan` + **`saveAndFlush` ngay `AcuteUrticariaRecord` (`CAP`) hoặc `ChronicUrticariaRecord` (`MAN`)** trong cùng `@Transactional`, lưu `medical_record_answers`, quy thuộc `answer_images` nháp của `getCurrentUserId()` (cập nhật `ma_ho_so` trên `answer_images` + `tepdinhkem` cho `question_id` nằm trong `answers[]`, xóa dòng `answer_images` nháp bị strip nhưng giữ nguyên `tepdinhkem`), đồng bộ mềm best-effort `q-onset-date`/`q-acute-onset-date` và `q-doctor-diagnosis`/`q-acute-doctor-diagnosis`, trả `201 Created` `SlideMedicalRecordDetailResponse`.
  2. **Tra cứu Danh sách, Summary & Chi tiết chuẩn Slide (`medrec04`, `medrec05`, `medrec06`, `medrec08`, `medrec13`):**
     - `GET /api/v1/medical-records/my-records` (`PATIENT`): lọc `status?`, `page` (mặc định `1`), `limit` (mặc định `20`) cho `getCurrentPersonId()` → trả `SlidePaginatedResponse<SlideMedicalRecordSummaryResponse>`.
     - `GET /api/v1/medical-records` (`DOCTOR`/`ADMIN`): nhận `status?`, `patient_id?`, `assigned_doctor_id?`, `page` (mặc định `1`), `limit` (mặc định `10`, fallback đọc `size` nếu thiếu `limit`) → trả `SlidePaginatedResponse<SlideMedicalRecordSummaryResponse>`.
     - `GET /api/v1/medical-records/{id}/summary` & `GET /api/v1/medical-records/{id}`: kiểm tra quyền xem cho `PATIENT` chủ hồ sơ (`"1009"`/`"3106"` khi xem người khác) hoặc `DOCTOR`/`ADMIN`; với hồ sơ cũ `template_id IS NULL`, suy diễn mặc định `'tmpl-urticaria-acute-v1'` (`CAP`) hoặc `'tmpl-urticaria-v1'` (`MAN`) và nhúng `template` 4 tầng từ `TemplateService` cùng `answers[]` (kèm `attachments[]` từ `answer_images`).
  3. **Điều phối Ca khám Bác sĩ & Cập nhật Câu trả lời (`medrec07`, `medrec10`, `medrec11`):**
     - `POST /api/v1/medical-records/{id}/claim` (`DOCTOR`/`ADMIN`): khóa ghi `PESSIMISTIC_WRITE` dòng `hosobenhan`; nếu không thấy → `"9994"` (`404`); nếu `status != 'pending'` → `"1010"` (`409`); chuyển sang `'in_progress'`, gán `ma_bac_si_phu_trach = getCurrentPersonId()`, đặt `thoi_diem_kham_lan_dau` nếu `null`, gọi `ExamService#ensurePrimaryVisitBridge(recordId, doctorPersonId)` tạo đồng bộ `phienkham` + `phienkhamcap`/`phienkhamman`, trả `200 OK` `SlideMedicalRecordSummaryResponse`.
     - `PUT /api/v1/medical-records/{id}/answers`: chặn hồ sơ đã `completed`/`cancelled` bằng `"1010"` (`409`). Với `PATIENT`: phải đúng chủ hồ sơ và chỉ được ghi câu hỏi thuộc section `filled_by IN ('patient', 'patdoc')` (ghi section `'doctor'` → `"1009"` `403`). Với `DOCTOR`: nếu `ma_bac_si_phu_trach != null && !ma_bac_si_phu_trach.equals(getCurrentPersonId())` (hoặc chưa được gán bác sĩ khi luồng yêu cầu bác sĩ phụ trách) → `"1009"` (`403`). Upsert theo `(ma_ho_so, question_id)`, đồng bộ mềm best-effort và trả `SlideMedicalRecordDetailResponse`.
     - `POST /api/v1/medical-records/{id}/close`: chỉ `DOCTOR` phụ trách (`ma_bac_si_phu_trach != null && ma_bac_si_phu_trach.equals(getCurrentPersonId())`, sai → `"1009"` `403`), hồ sơ chưa kết thúc (`"1010"` `409`), nhận `status IN ('completed', 'cancelled')` (khác → `"2003"` `400`) và `instructions?`, cập nhật `hosobenhan.trang_thai`, `hosobenhan.dan_do`, `hosobenhan.thoi_diem_hoan_tat = OffsetDateTime.now()`, đồng bộ `phienkham.dan_do` trên phiên khám mới nhất, trả `SlideMedicalRecordDetailResponse`.
  4. **Chuẩn hóa `403 → "1009"`:** Đổi `SecurityConfig.customAccessDeniedHandler` và `GlobalExceptionHandler.handleAccessDeniedException` từ `ErrorCode.ADMIN_ROLE_REQUIRED` (`"3102"`) sang `ErrorCode.SLIDE_FORBIDDEN` (`"1009"`, HTTP `403`).
- **Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ (từ `HANDOFF.md` & Mobile Zod):**
  - **Khóa phân trang chuẩn Slide:** Bắt buộc trả `{ items, page, limit, total_records, total_pages }` (`page` 1-based; **tuyệt đối không** trả `content/number/totalElements`).
  - **Khóa `MedicalRecordSummary`:** `{ id, patient_id, patient_name, template_id, template_name, assigned_doctor_id, assigned_doctor_name, status, instructions, created_at, updated_at, completed_at }` (`created_at` bắt buộc là chuỗi ISO-8601 không `null`).
  - **Bẫy lệch ID Client Guard (`assigned_doctor_id`):** Trên Mobile, `authMapper.ts` gán `session.user.id = String(user_id)` (`= taikhoan.ma_tai_khoan`), và `clinicalRepository.ts` / `doctorCaseDetailRepository.ts` so sánh trực tiếp `assignedDoctorId === session.user.id`. Do đó, dù khóa ngoại DB `hosobenhan.ma_bac_si_phu_trach` lưu `nhanvien.ma_nhan_vien` (`= nguoi.ma_nguoi`), khi xuất JSON `assigned_doctor_id` **phải tra `UserAccountRepository` để trả `String.valueOf(ma_tai_khoan)`** của bác sĩ đó (chỉ fallback `String.valueOf(ma_nhan_vien)` khi dữ liệu seed không có `taikhoan`). Ở chiều nhận query `?assigned_doctor_id=X`, ưu tiên giải tham chiếu `taikhoan.ma_tai_khoan -> ma_nguoi` trước khi coi `X` là `ma_nhan_vien`.
  - **Bẫy lọc `patient_id` trên hàng đợi Bác sĩ:** Ô tìm kiếm của màn hình hàng đợi Bác sĩ gửi cả chuỗi họ tên bệnh nhân vào tham số query `patient_id` (`doctorPendingRepository.ts` dòng 105). **Tuyệt đối không** ép `Long.parseLong(patient_id)` gây lỗi `400`; nếu `patient_id` là số nguyên dương thì lọc theo `ma_benh_nhan` (fallback `taikhoan.ma_tai_khoan -> ma_nguoi`) kết hợp tên, nếu không phải số thì lọc `LOWER(nguoi.ho_ten) LIKE LOWER('%' || q || '%')`.
  - **Bẫy mã lỗi:** `AccessDeniedException` trả `"1009"` (`403`, không trả `"3102"`), tranh chấp `claim` hoặc sửa/đóng hồ sơ đã `completed`/`cancelled` trả `"1010"` (`409`). Giữ nguyên mã `"3106"` trên các hàm chuyên khoa cũ đang có test khóa cứng `"3106"`.

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `src/main/java/com/example/drmayday/features/security/SecurityConfig.java` | `SecurityConfig#customAccessDeniedHandler` | Sửa | Trả `ErrorCode.SLIDE_FORBIDDEN` (`"1009"`) thay vì `"3102"` |
| `src/main/java/com/example/drmayday/common/exception/GlobalExceptionHandler.java` | `GlobalExceptionHandler#handleAccessDeniedException` | Sửa | Trả `ErrorCode.SLIDE_FORBIDDEN` (`"1009"`) cho `AccessDeniedException` |
| `src/main/java/com/example/drmayday/entity/MedicalRecord.java` | `MedicalRecord` | Sửa | Thêm `templateId`, `assignedDoctorId`, `instructions`, `createdAt`, `updatedAt`, `completedAt` |
| `src/main/java/com/example/drmayday/entity/ClassifyQuestion.java` | `ClassifyQuestion`, `ClassifyQuestionOption` | Tạo mới | Ánh xạ `classify_questions` và `classify_question_options` |
| `src/main/java/com/example/drmayday/entity/MedicalRecordAnswer.java` | `MedicalRecordAnswer` | Tạo mới | Ánh xạ `medical_record_answers` (`UNIQUE (ma_ho_so, question_id)`) |
| `src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java` | `MedicalRecordRepository` | Sửa | Thêm `@Lock(PESSIMISTIC_WRITE) findByIdForUpdate`, query lọc Slide queue, và `findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc` (seam cho `08`) |
| `src/main/java/com/example/drmayday/repository/MedicalVisitRepository.java` | `MedicalVisitRepository` | Sửa | Thêm `findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc` |
| `src/main/java/com/example/drmayday/repository/UserAccountRepository.java` | `UserAccountRepository` | Sửa | Thêm `findByPerson_PersonId(Long)` và `findByPerson_PersonIdIn(Collection<Long>)` (seam cho cả `06` và `11`) |
| `src/main/java/com/example/drmayday/repository/ClassifyQuestionRepository.java` | `ClassifyQuestionRepository`, `ClassifyQuestionOptionRepository`, `MedicalRecordAnswerRepository` | Tạo mới | Các repository cho câu hỏi phân loại và câu trả lời bệnh án |
| `src/main/java/com/example/drmayday/features/medicalrecord/service/ExamService.java` | `ExamService#ensurePrimaryVisitBridge` | Sửa | Khai báo `MedicalVisit ensurePrimaryVisitBridge(Long recordId, Long doctorPersonId)` cho `06` và seam cho `09` |
| `src/main/java/com/example/drmayday/features/medicalrecord/service/impl/ExamServiceImpl.java` | `ExamServiceImpl` | Sửa | Tiêm thêm `AcuteVisitRepository`, `ChronicVisitRepository` để chèn đồng bộ `phienkhamcap`/`phienkhamman` cả trong `createExam` lẫn `ensurePrimaryVisitBridge` |
| `src/main/java/com/example/drmayday/features/medicalrecord/controller/MedicalRecordController.java` | `MedicalRecordController` | Sửa | Triển khai đầy đủ `medrec01..08`, `medrec10`, `medrec11`, `medrec13`; giữ nguyên `PUT/DELETE /{id}` và `/self-history` |
| `src/main/java/com/example/drmayday/features/medicalrecord/service/MedicalRecordService.java` | `MedicalRecordService`, `MedicalRecordServiceImpl` | Sửa | Bổ sung các phương thức Slide + Subtype/Visit Bridge; giữ nguyên các phương thức phục vụ `PatientMedicalRecordController` |
| `src/main/java/com/example/drmayday/features/medicalrecord/dto/SlideMedicalRecordDetailResponse.java` | Các DTO `Slide*` & `Classify*` | Tạo mới | Khớp tuyệt đối Zod schema trên `patientRecordRepository.ts`, `doctorPendingRepository.ts`, `doctorCaseDetailRepository.ts` |
| `src/test/java/com/example/drmayday/common/exception/GlobalExceptionHandlerTest.java` | `GlobalExceptionHandlerTest` | Test (sửa) | Bổ sung test `AccessDeniedException` trả HTTP `403` + `code = "1009"` |
| `src/test/java/com/example/drmayday/features/medicalrecord/service/ExamServiceImplTest.java` | `ExamServiceImplTest` | Test (sửa) | Cập nhật mock `AcuteVisitRepository`/`ChronicVisitRepository` và test `ensurePrimaryVisitBridge` |
| `src/test/java/com/example/drmayday/features/medicalrecord/controller/MedicalRecordControllerTest.java` | `MedicalRecordControllerTest`, `MedicalRecordServiceImplTest` | Test (tạo mới) | Kiểm thử toàn bộ `medrec01..13`, cầu nối `CAP`/`MAN` + `phienkham`, ánh xạ `assigned_doctor_id`, lọc tên bệnh nhân, `1009`/`1010`/`9994` |
| `src/main/java/com/example/drmayday/features/medicalrecord/controller/PatientMedicalRecordController.java` | `PatientMedicalRecordController` | Chỉ đọc | Bảo toàn nguyên vẹn `/api/v1/patients/{patient_id}/medical-records` và `/history` |

- **State / Type / API / Event contract:**
  - Seam bắt buộc cho Wave 4 & Wave 5:
    1. `MedicalRecordRepository#findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc(Long patientId, Collection<String> statuses)` để [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) giải tham chiếu `"mr-active-001"` mà không cần sửa `MedicalRecordRepository`.
    2. `ExamService#ensurePrimaryVisitBridge(Long recordId, Long doctorPersonId)` để [./09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) lấy/tạo `phienkham` khi kê đơn mà không cần sửa `ExamServiceImpl`.
    3. `UserAccountRepository#findByPerson_PersonId(Long personId)` để [./11-notifications-and-device-tokens.md](./11-notifications-and-device-tokens.md) tra tài khoản nhận thông báo của bệnh nhân.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` (mục 2, 3, 4.2), `docs/epic/HANDOFF.md`, `../DrMayDayMobile/src/features/medical-record/api/patientRecordRepository.ts`, `../DrMayDayMobile/src/features/doctor/api/doctorPendingRepository.ts`, `../DrMayDayMobile/src/features/doctor/api/doctorCaseDetailRepository.ts`.
- **Độ tươi ngữ cảnh**: Khảo sát ngày `2026-12-01`; đối chiếu `git diff` sau khi [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) merge vào `main` trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:**
  - [./01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md) *(đã merge)* — Các hằng mã lỗi `SLIDE_FORBIDDEN("1009")`, `SLIDE_CONFLICT("1010")`, `SLIDE_NOT_FOUND("9994")`.
  - [./03-epic-dynamic-record-hybrid-bridge.md](./03-epic-dynamic-record-hybrid-bridge.md) *(đã merge)* — Toàn bộ quy tắc Subtype/Visit Bridge và ánh xạ định danh `patient_id` vs `assigned_doctor_id`.
  - [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — Schema DB đã tích hợp trong `sql/init.sql`, các Entity/Repository của `FormTemplate*` & `AnswerImage`, cùng `TemplateService#getTemplateById`.
- **Bàn giao cho `blocks`:**
  - [./08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) — Bàn giao `MedicalRecord` mở rộng và `findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc`.
  - [./09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) — Bàn giao `MedicalRecord#getAssignedDoctorId` và `ExamService#ensurePrimaryVisitBridge`.
  - [./10-lab-request-module.md](./10-lab-request-module.md) — Bàn giao `MedicalRecord#getAssignedDoctorId` và chuẩn lỗi `403 → "1009"`.
- **Lưu ý chồng lấn (Overlap):** Chạy song song hoàn toàn an toàn với [./07-uas7-slide-routes-and-dto.md](./07-uas7-slide-routes-and-dto.md) ở Wave 3 (`07` chỉ chạm `DailyUasLog*` và `features/uas7/**`, chỉ đọc phương thức có sẵn `findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc` trên `MedicalRecordRepository`). Tuyệt đối không sửa `sql/init.sql`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Không sửa `PatientMedicalRecordController`, `ExamController`, `ExamFindingsController`, `AcuteDiagnosisController`, `ChronicDiagnosisController`, `VitalSignsController`, `LesionDetailsController`, `MedicalRecordContextController`.
- Không sửa `sql/init.sql` hoặc package `features/template/**`, `features/uas7/**`.
- Không chạm vào code `DrMayDayMobile`.
- Không mở rộng refactor ngoài vùng `files_owned`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `GET /api/v1/medical-records/classify-questions` và `POST /api/v1/medical-records/classify` định tuyến chính xác `< 6 tuần` sang `'tmpl-urticaria-acute-v1'` (`CAP`) và `>= 6 tuần` sang `'tmpl-urticaria-v1'` (`MAN`).
- [ ] `POST /api/v1/medical-records` khởi tạo đồng bộ `hosobenhan` + bản ghi con `CAP`/`MAN` + `medical_record_answers`, quy thuộc `answer_images` nháp của tài khoản hiện tại về hồ sơ mới (xóa các liên kết `answer_images` nháp bị strip nhưng giữ nguyên `tepdinhkem`), và chặn tạo trùng khi đã có hồ sơ active bằng `"1010"` (`409`).
- [ ] `GET /api/v1/medical-records`, `GET /api/v1/medical-records/my-records`, `GET /api/v1/medical-records/{id}/summary`, `GET /api/v1/medical-records/{id}` trả đúng schema phân trang `{ items, page, limit, total_records, total_pages }` và chi tiết chuẩn Slide; lọc `patient_id` nhận được cả chuỗi họ tên lẫn mã số; suy diễn `template_id` mặc định cho hồ sơ cũ `template_id IS NULL`.
- [ ] `POST /api/v1/medical-records/{id}/claim` khóa chống tranh chấp (`status != 'pending'` → `"1010"` `409`), tự tạo cầu nối `phienkham` + `phienkhamcap`/`phienkhamman`, và xuất `assigned_doctor_id` theo `taikhoan.ma_tai_khoan` của bác sĩ.
- [ ] `PUT /api/v1/medical-records/{id}/answers` và `POST /api/v1/medical-records/{id}/close` kiểm tra đúng vai trò/section/`assigned_doctor_id` (`"1009"` `403`), chặn ca đã đóng (`"1010"` `409`), đồng bộ `instructions` sang `hosobenhan.dan_do` + `phienkham.dan_do` và đồng bộ mềm `q-onset-date` / `q-doctor-diagnosis`.
- [ ] `SecurityConfig` và `GlobalExceptionHandler` trả `"1009"` cho `AccessDeniedException`, đồng thời toàn bộ test cũ (`PatientMedicalRecordControllerTest`, `ExamServiceImplTest`, v.v.) và test mới xanh 100%.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=MedicalRecordControllerTest,MedicalRecordServiceImplTest,PatientMedicalRecordControllerTest,ExamServiceImplTest,GlobalExceptionHandlerTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng (sau khi merge cả `05` và `06`, bật `USE_MOCK.medicalRecord = false` và `USE_MOCK.doctor = false` để kiểm thử luồng Bệnh nhân nộp bệnh án → Bác sĩ tìm kiếm, `claim`, điền đánh giá và `close`).

## 7. Điểm mở đầu cho `combo-feature`

- Lưu ý ngay từ đầu: `ExamServiceImplTest.java` dùng `@InjectMocks` cho `ExamServiceImpl` — khi thêm `AcuteVisitRepository` và `ChronicVisitRepository` vào `ExamServiceImpl`, hãy khai báo ngay 2 `@Mock` tương ứng trong `ExamServiceImplTest` để giữ xanh các test `createExam` cũ.
- 3 điểm chi tiết cần rà nhanh ở pha `grilling`:
  1. Khi `DOCTOR` gọi `PUT /api/v1/medical-records/{id}/answers` trên ca khám còn ở trạng thái `'pending'` (`ma_bac_si_phu_trach == null`, chưa bấm `claim`), hệ thống từ chối ngay bằng `"1009"` (`403` — buộc phải `claim` trước) đúng theo mục 2 bảng phân quyền của `DYNAMIC_RECORD_BRIDGE_SPEC.md`.
  2. Với hồ sơ cũ được tạo qua API chuyên khoa (`thoi_diem_tao` có default DB nhưng trong test in-memory có thể `null`), đảm bảo `SlideMedicalRecordSummaryResponse` fallback `createdAt` sang `firstVisitAt` hoặc `OffsetDateTime.now()` để không bao giờ vi phạm `created_at: z.string()` của Mobile.
  3. Kiểm tra kỹ Jackson 3 (`tools.jackson.databind` bật sẵn `FAIL_ON_UNKNOWN_PROPERTIES` trên Spring Boot 4.2.0) đối với mọi payload request của Mobile (`medrec02`, `medrec03`, `medrec10`, `medrec11`).
