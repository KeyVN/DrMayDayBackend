---
id: "05"
title: "Xây mới DoctorPatientController (GET/POST /api/v1/doctor/patients) trên Person và Patient"
type: task-brief
wave: 2
size: M
status: pending
primary_skill: combo-feature
supporting_skill: none
suggested_branch: feat/doctor-patients-api
blocked_by:
  - ./01-auth-signup-and-slide-error-codes.md
blocks: []
files_owned:
  - src/main/java/com/example/drmayday/repository/PatientRepository.java
  - src/main/java/com/example/drmayday/features/doctor/controller/DoctorPatientController.java
  - src/main/java/com/example/drmayday/features/doctor/dto/CreateDoctorPatientRequest.java
  - src/main/java/com/example/drmayday/features/doctor/dto/DoctorPatientPageResponse.java
  - src/main/java/com/example/drmayday/features/doctor/dto/DoctorPatientResponse.java
  - src/main/java/com/example/drmayday/features/doctor/service/DoctorPatientService.java
  - src/main/java/com/example/drmayday/features/doctor/service/impl/DoctorPatientServiceImpl.java
  - src/test/java/com/example/drmayday/features/doctor/controller/DoctorPatientControllerTest.java
  - src/test/java/com/example/drmayday/features/doctor/service/impl/DoctorPatientServiceImplTest.java
files_additive_hub: []
files_readonly:
  - src/main/java/com/example/drmayday/common/dto/BaseResponse.java
  - src/main/java/com/example/drmayday/common/exception/ErrorCode.java
  - src/main/java/com/example/drmayday/entity/Person.java
  - src/main/java/com/example/drmayday/entity/Patient.java
  - src/main/java/com/example/drmayday/repository/PersonRepository.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/java/com/example/drmayday/features/auth/service/impl/AuthServiceImpl.java
  - src/main/java/com/example/drmayday/features/admin/service/impl/AdminServiceImpl.java
  - src/main/java/com/example/drmayday/features/profile/dto/PatientProfileResponse.java
---

# 05: Xây mới DoctorPatientController (GET/POST /api/v1/doctor/patients) trên Person và Patient

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-feature`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 2 chạy song song với [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/doctor-patients-api` tách từ `main`** *([./01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md) ở Wave 1 đã merge trên `main`)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `05` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Cung cấp 2 API quản lý bệnh nhân dành cho Bác sĩ (`GET /api/v1/doctor/patients` tìm kiếm/lọc phân trang và `POST /api/v1/doctor/patients` tạo mới hồ sơ bệnh nhân) khớp tuyệt đối với Zod schema `doctorPatientRepository.ts` trên `DrMayDayMobile`, hoàn tất nửa đầu của cờ `USE_MOCK.doctor`.
- **Yêu cầu gốc từ backlog:** Xây mới cụm endpoint `/api/v1/doctor/patients` (`docpat01`, `docpat02`) theo chuẩn `DrMayDayMobile` bằng `combo-feature`, tái sử dụng các Entity `Person` (`nguoi`) và `Patient` (`benhnhan`) sẵn có.

## 2. Hiện trạng & Hành vi mục tiêu

- **Hiện trạng (As-Is):**
  - Backend đã có bảng `nguoi` (`Person`) và `benhnhan` (`Patient`), nhưng chỉ mở API quản lý tại `/api/v1/admin/patients` giới hạn cứng `@PreAuthorize("hasRole('ADMIN')")`, trả schema `AdminPageResponse` (`items`, `page`, `page_size`, `total_items`, `total_pages`) và không hỗ trợ lọc theo giới tính hay khoảng năm sinh (`min_year`, `max_year`).
  - Khác với `profileRepository.ts`, `doctorPatientRepository.ts` trên Mobile **không đi qua `profileMapper`** mà gửi/nhận trực tiếp schema Slide (`gender: "male" | "female" | "other"`, `year_of_birth`, `career`, `ethnic`, `hamlet_address`, `commune_address`, `city_address`, `work_place`, `health_insurance_number`, `health_insurance_validate`, `next_of_kin_name`, `next_of_kin_phone`, `first_visit`).
- **Mục tiêu (To-Be):**
  - Mở `DoctorPatientController` tại `/api/v1/doctor/patients` với `@PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")`:
    1. `GET /api/v1/doctor/patients`: nhận query `page` (mặc định `1`), `limit` (mặc định `10`), `keyword` (tìm theo `fullName`, `phoneNumber`, `healthInsuranceNumber`, `hisCode`), `gender` (`male`/`female`/`other`), `min_year`, `max_year` (lọc theo `YEAR(p.birthDate)` trong khoảng `[min_year, max_year]`, khi `min_year == max_year` khớp chính xác năm sinh đó); trả `DoctorPatientPageResponse` gồm `{ items, page, limit, total_records, total_pages }`.
    2. `POST /api/v1/doctor/patients`: nhận `CreateDoctorPatientRequest` chuẩn Slide, khởi tạo `Person` + `Patient` trong 1 transaction (map `year_of_birth` → `LocalDate.of(year, 1, 1)`, `male/female/other` ↔ `'Nam'/'Nu'/null`, chuẩn hóa `career` tự do về 5 giá trị hợp lệ của `ck_benh_nhan_nghe_nghiep` `'Cong nhan' | 'Nong dan' | 'Hoc sinh - Sinh vien' | 'Can bo cong chuc' | 'Khac'`, địa chỉ 3 cấp `hamlet_address`/`commune_address`/`city_address` ↔ `streetAddress`/`communeWard`/`provinceCity`) và trả `201 Created` `DoctorPatientResponse`.
- **Edge cases & Xử lý lỗi:**
  - `min_year > max_year` hoặc `page < 1` hoặc `limit < 1` / `limit > 100`: ném `ErrorCode.INVALID_PARAMETER_VALUE` (`"2003"`, HTTP `400`).
  - Sai định dạng số điện thoại 10 số `^0[0-9]{9}$` (trên `phone` hoặc `next_of_kin_phone` khi có nhập) hoặc `year_of_birth` nằm ở tương lai (`> LocalDate.now().getYear()`, vi phạm `ck_nguoi_ngay_sinh`): ném `ErrorCode.INVALID_PHONE_NUMBER_FORMAT` (`"2004"`) / `INVALID_PARAMETER_VALUE` (`"2003"`).
  - Trùng số điện thoại với bệnh nhân đã có hồ sơ hoặc trùng số thẻ BHYT (nếu kiểm tra chống tạo trùng bệnh nhân tại quầy): trả `ErrorCode.SLIDE_CONFLICT` (`"1010"`, HTTP `409`) nhận từ task `01`.
  - Người gọi mang role `PATIENT`/`BENH_NHAN`: bị từ chối với HTTP `403`.
  - **Điểm khóa Schema & Bẫy thực thi từ `DrMayDayMobile/src/features/doctor/api/doctorPatientRepository.ts` + đồng bộ Wave 1:**
    - **Bẫy ép kiểu `zodStringNumber` cho `year_of_birth` và `phone`:** Bệnh nhân tự đăng ký qua `POST /api/v1/auth/signup` (từ task `01` đã merge trên `main`) được lưu `Person.birthDate = null` và `Person.gender = null`. Trong khi đó `doctorPatientDtoSchema` quy định `year_of_birth: zodStringNumber` (**từ chối `null`**) và `phone: z.string()` (**từ chối `null`**). Do đó khi xuất `DoctorPatientResponse`, nếu `birthDate == null` phải trả `year_of_birth = 0` (số hữu hạn để vượt qua `zodStringNumber`), nếu `phoneNumber == null` trả `""`, và nếu `gender == null` trả `"other"`.
    - **Đồng bộ định danh `patient_id` (ADR-0001):** Trường `id` trên `DoctorPatientResponse` bắt buộc xuất `String.valueOf(patient.getPatientId())` (`= benhnhan.ma_benh_nhan = nguoi.ma_nguoi`) để khớp tuyệt đối hệ quy chiếu `patient_id` của toàn bộ API Slide. `AuthServiceImpl#signup` trên `main` đã hỗ trợ tự động gắn `UserAccount` mới vào `Person`/`Patient` có sẵn nếu bệnh nhân được Bác sĩ tạo tại quầy trước rồi mới tự đăng ký tài khoản sau.

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `src/main/java/com/example/drmayday/repository/PatientRepository.java` | `PatientRepository#searchDoctorPatients` | Sửa | Bổ sung JPQL tìm kiếm phân trang kết hợp `keyword`, `gender`, `minBirthDate`/`maxBirthDate`, chỉ thêm hàm mới, giữ nguyên `searchAdminPatients` |
| `src/main/java/com/example/drmayday/features/doctor/controller/DoctorPatientController.java` | `DoctorPatientController` | Tạo mới | Mở `GET /api/v1/doctor/patients` và `POST /api/v1/doctor/patients` |
| `src/main/java/com/example/drmayday/features/doctor/dto/CreateDoctorPatientRequest.java` | `CreateDoctorPatientRequest` | Tạo mới | Khớp `CreateDoctorPatientPayload` của Mobile |
| `src/main/java/com/example/drmayday/features/doctor/dto/DoctorPatientResponse.java` | `DoctorPatientResponse` | Tạo mới | Khớp `doctorPatientDtoSchema` (`id`, `full_name`, `phone`, `gender`, `year_of_birth`, `career`, `ethnic`, `hamlet_address`, `commune_address`, `city_address`, `work_place`, `health_insurance_number`, `health_insurance_validate`, `next_of_kin_name`, `next_of_kin_phone`, `first_visit`, `created_at`) |
| `src/main/java/com/example/drmayday/features/doctor/dto/DoctorPatientPageResponse.java` | `DoctorPatientPageResponse` | Tạo mới | Khớp `PaginatedResponse` (`items`, `page`, `limit`, `total_records`, `total_pages`) |
| `src/main/java/com/example/drmayday/features/doctor/service/DoctorPatientService.java` | `DoctorPatientService` | Tạo mới | Interface nghiệp vụ tìm kiếm và tạo hồ sơ bệnh nhân cho Bác sĩ |
| `src/main/java/com/example/drmayday/features/doctor/service/impl/DoctorPatientServiceImpl.java` | `DoctorPatientServiceImpl` | Tạo mới | Ánh xạ 2 chiều Slide DTO ↔ `Person`/`Patient`, tôn trọng toàn bộ SQL CHECK trong `init.sql` |
| `src/test/java/com/example/drmayday/features/doctor/controller/DoctorPatientControllerTest.java` | `DoctorPatientControllerTest` | Test (tạo mới) | Kiểm thử phân quyền `DOCTOR` vs `PATIENT`, lọc `min_year`/`max_year`/`gender`/`keyword` và tạo mới `201` |
| `src/test/java/com/example/drmayday/features/doctor/service/impl/DoctorPatientServiceImplTest.java` | `DoctorPatientServiceImplTest` | Test (tạo mới) | Kiểm thử chuẩn hóa `gender`, `career`, `birthDate`, lỗi trùng SĐT `1010` |
| `src/main/java/com/example/drmayday/common/exception/ErrorCode.java` | `ErrorCode` | Chỉ đọc | Tái sử dụng các mã lỗi Slide đã thêm từ task `01` |
| `src/main/java/com/example/drmayday/entity/Patient.java` | `Patient` | Chỉ đọc | Tham chiếu cấu trúc `@MapsId` nối 1-1 với `Person` |

- **State / Type / API / Event contract:**
  - `GET /api/v1/doctor/patients?page=1&limit=10&keyword=An&gender=male&min_year=1980&max_year=1995` → `200 OK` `{ "code": "1000", "data": { "items": [DoctorPatientResponse], "page": 1, "limit": 10, "total_records": 1, "total_pages": 1 } }`.
  - `POST /api/v1/doctor/patients` → `201 Created` `{ "code": "1001", "data": DoctorPatientResponse }`.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `../DrMayDayMobile/src/contracts/medicalRecord.contract.ts` (`DoctorPatientSearchParams`, `DoctorPatientCreatePayload`), `../DrMayDayMobile/src/features/doctor/api/doctorPatientRepository.ts`, `../DrMayDayMobile/src/features/doctor/patients/utils/birthYearFilter.ts`, `sql/init.sql` (`nguoi`, `benhnhan`).
- **Độ tươi ngữ cảnh**: Đã đồng bộ Resume Dispatch ngày `2026-12-01` sau khi Wave 1 (`01`, `02`, `03`) merge vào `main`; đối chiếu `git diff` mới nhất trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:** [./01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md) *(đã merge)* — Đã cung cấp hằng mã lỗi chuẩn Slide (`SLIDE_CONFLICT` `"1010"`, `SLIDE_FORBIDDEN` `"1009"`, `SLIDE_NOT_FOUND` `"9994"`) trong `ErrorCode.java` và luồng `AuthServiceImpl#signup` tự liên kết vào `Person`/`Patient` có sẵn khi chưa có `UserAccount`.
- **Bàn giao cho `blocks`:** Không có phụ thuộc code trực tiếp (lưu ý trên Mobile chỉ tắt cờ `USE_MOCK.doctor = false` sau khi cả task `05` này và [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) ở Wave 3 cùng hoàn tất).
- **Lưu ý chồng lấn (Overlap):** `files_owned` nằm gọn trong package mới `features/doctor/**` và chỉ thêm query hàm mới vào `PatientRepository.java`, không đụng `sql/init.sql` hay `DatabaseSeeder.java` của [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) ở cùng Wave 2.

## 5. Phạm vi Loại trừ (Out of Scope)

- Không triển khai các API hàng đợi ca khám, `claim` hay `close` bệnh án của Bác sĩ (`medrec04..11` — thuộc [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) ở Wave 3).
- Không sửa `sql/init.sql`, `Person.java` hay `Patient.java` (trường `work_place` không có cột riêng trong `benhnhan` nên trả `null` hoặc xử lý an toàn mà không đổi schema; `first_visit` tính động hoặc mặc định `true` nếu bệnh nhân chưa có hồ sơ khám).
- Không chạm vào code `DrMayDayMobile`.
- Không mở rộng refactor ngoài vùng `files_owned`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `GET /api/v1/doctor/patients` lọc chính xác theo `keyword`, `gender` (`male` → `'Nam'`, `female` → `'Nu'`, `other` → `IS NULL`), khoảng năm sinh `[min_year, max_year]` (dùng khoảng `LocalDate` `min_year-01-01` .. `max_year-12-31` để tận dụng tốt index/kiểu `DATE` trên PostgreSQL) và trả đúng cấu trúc phân trang `items`, `page`, `limit`, `total_records`, `total_pages`.
- [ ] `POST /api/v1/doctor/patients` tạo thành công cặp `Person` + `Patient` với cả `career` tự do (ví dụ `"Kỹ sư xây dựng"` được chuẩn hóa về `'Khac'` mà không vi phạm `ck_benh_nhan_nghe_nghiep`), trả `201 Created` vượt qua `doctorPatientDtoSchema` của Mobile.
- [ ] Toàn bộ unit test và controller test mới cùng suite test toàn repo xanh 100%.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=DoctorPatientControllerTest,DoctorPatientServiceImplTest,AdminControllerTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng.

## 7. Điểm mở đầu cho `combo-feature`

- 3 điểm mờ gợi ý cho pha `grilling` trước khi chốt `to-spec`/`tdd`:
  1. Khi Bác sĩ gọi `POST /api/v1/doctor/patients` với một số điện thoại đã tồn tại trong bảng `nguoi`/`benhnhan`, hệ thống nên trả lỗi xung đột `1010` (`SLIDE_CONFLICT`) ngay hay cho phép trùng SĐT người thân theo chú thích của `nguoi.so_dien_thoai`? (Gợi ý mặc định: nếu đã tồn tại `Patient` có cùng SĐT chính `Person.phoneNumber`, trả `1010` khớp hành vi `createDoctorPatientMock` trên Mobile).
  2. Cách tính cờ `first_visit` trong `DoctorPatientResponse`: truy vấn xem `patientId` đã có bản ghi nào trong `hosobenhan` chưa (`!existsByPatientId`), hay trả mặc định `true` khi mới tạo?
  3. Khi `gender = "other"` được gửi lúc lọc `GET /api/v1/doctor/patients`, lọc các bản ghi có `p.gender IS NULL` để đồng nhất với chiều lưu `other -> null` (do `ck_nguoi_gioi_tinh` chỉ cho phép `'Nam'` hoặc `'Nu'`).
