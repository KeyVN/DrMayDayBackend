---
id: "01"
title: "Mở POST /api/v1/auth/signup và bổ sung hằng mã lỗi chuẩn Slide"
type: task-brief
wave: 1
size: S
status: done
primary_skill: combo-adjust
supporting_skill: none
suggested_branch: feat/auth-signup-slide-errors
blocked_by: []
blocks:
  - ./05-doctor-patients-search-and-create.md
  - ./06-medical-record-and-doctor-case-bridge.md
files_owned:
  - src/main/java/com/example/drmayday/common/exception/ErrorCode.java
  - src/main/java/com/example/drmayday/features/auth/controller/AuthController.java
  - src/main/java/com/example/drmayday/features/auth/dto/SignupRequest.java
  - src/main/java/com/example/drmayday/features/auth/service/AuthService.java
  - src/main/java/com/example/drmayday/features/auth/service/impl/AuthServiceImpl.java
  - src/test/java/com/example/drmayday/features/auth/controller/AuthControllerTest.java
  - src/test/java/com/example/drmayday/features/auth/service/impl/AuthServiceImplTest.java
files_additive_hub: []
files_readonly:
  - src/main/java/com/example/drmayday/common/dto/BaseResponse.java
  - src/main/java/com/example/drmayday/features/auth/dto/LoginResponse.java
  - src/main/java/com/example/drmayday/features/security/SecurityConfig.java
  - src/main/java/com/example/drmayday/features/security/JwtTokenProvider.java
  - src/main/java/com/example/drmayday/entity/Person.java
  - src/main/java/com/example/drmayday/entity/Patient.java
  - src/main/java/com/example/drmayday/entity/UserAccount.java
  - src/main/java/com/example/drmayday/entity/Role.java
  - src/main/java/com/example/drmayday/repository/PersonRepository.java
  - src/main/java/com/example/drmayday/repository/PatientRepository.java
  - src/main/java/com/example/drmayday/repository/UserAccountRepository.java
  - src/main/java/com/example/drmayday/repository/RoleRepository.java
---

# 01: Mở POST /api/v1/auth/signup và bổ sung hằng mã lỗi chuẩn Slide

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-adjust`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 1 chạy song song với `02-media-image-attachments-compat.md` và `03-epic-dynamic-record-hybrid-bridge.md` — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/auth-signup-slide-errors` tách từ `main`**.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `01` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Hoàn thiện endpoint đăng ký tài khoản bệnh nhân `POST /api/v1/auth/signup` phát hành ngay phiên đăng nhập JWT để tắt cờ `USE_MOCK.signup` trên `DrMayDayMobile`, đồng thời bổ sung bộ hằng mã lỗi chuẩn Slide vào `ErrorCode` làm nền tảng dùng chung cho các Wave tiếp theo.
- **Yêu cầu gốc từ backlog:** Đối chiếu `DrMayDayMobile` làm chuẩn tuyệt đối cho cờ `USE_MOCK.signup` (`authRepository.signup` + `authMapper.mapAuthResponseToSession`) và chỉnh sửa trên `AuthController` đã có bằng `combo-adjust`.

## 2. Hiện trạng & Hành vi mục tiêu

| Khía cạnh | Hành vi cũ (As-Is) | Hành vi mới (To-Be) |
| :--- | :--- | :--- |
| **Endpoint đăng ký** | `AuthController` mới có `/login`, `/logout`, `/forgot-password`, `/reset-password`, `/change-password`; tạo tài khoản bệnh nhân hiện phải qua 3 API `ADMIN` rời rạc (`createPerson` → `createPatient` → `createUser`). | Thêm `@PostMapping("/signup")` trên `AuthController` (đã được `SecurityConfig` cho phép qua `/api/v1/auth/**`), thực thi trong 1 transaction tạo đồng bộ `Person` (`nguoi`) + `Patient` (`benhnhan`) + `UserAccount` (`taikhoan`, vai trò `benh_nhan` / `role_id = 4`) và trả `ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.created(loginResponse))`. |
| **Ánh xạ Payload & Session** | Chưa có `SignupRequest`. | `SignupRequest` nhận JSON từ Mobile `{ phone, email?, password, confirm_password?, full_name, role? }` (`auth.contract.ts`), kiểm tra SĐT 10 số `^0[0-9]{9}$`, mật khẩu không rỗng, `confirm_password` nếu gửi lên phải khớp `password`, và chỉ cho phép đăng ký vai trò bệnh nhân (`PATIENT`/`BENH_NHAN` hoặc bỏ trống; từ chối `DOCTOR`/`ADMIN` trên cổng công khai). Phản hồi tái sử dụng `LoginResponse` (`access_token`, `user` chứa `user_id`, `full_name`, `phone_number`, `role_id`, `role_name`) tương thích 100% với `mapAuthResponseToSession` của Mobile. |
| **Mã lỗi tương thích `errorCodes.ts`** | `ErrorCode.USER_PHONE_ALREADY_EXISTS` mang mã `"3006"` (`CONFLICT`), nhưng `DrMayDayMobile/src/core/api/errorCodes.ts` đang ánh xạ cứng `'3006' -> '1009'` (*Không có quyền*) và `'3102' -> '1010'` (*Xung đột*). | **Giữ nguyên** các hằng `ErrorCode` cũ để không làm gãy test cũ; bổ sung thêm các hằng chuẩn Slide (`SLIDE_ATTACHMENT_LIMIT("1008", ..., BAD_REQUEST)`, `SLIDE_FORBIDDEN("1009", ..., FORBIDDEN)`, `SLIDE_CONFLICT("1010", ..., CONFLICT)`, `SLIDE_NOT_FOUND("9994", ..., NOT_FOUND)`). Luồng `signup` khi trùng SĐT/username ném `SLIDE_CONFLICT` (`"1010"`, HTTP `409`) để Mobile hiển thị đúng lỗi trùng số điện thoại. |

- **Edge cases & Xử lý lỗi:**
  - Trùng số điện thoại trên `taikhoan.ten_dang_nhap` hoặc đã có `UserAccount` gắn với `Person` mang SĐT đó: trả HTTP `409` kèm `code: "1010"` (`SLIDE_CONFLICT`). Nếu `nguoi` đã tồn tại (ví dụ được Bác sĩ tạo hồ sơ trước đó hoặc là người thân dùng SĐT, chưa có `taikhoan`): cần chốt rõ tạo mới hay liên kết an toàn mà không vi phạm `uq_tai_khoan_nguoi` và `uq_tai_khoan_ten_dang_nhap`.
  - Sai định dạng SĐT hoặc `confirm_password` không khớp `password`: trả lỗi validation/tham số (`2004` / `2003` — Mobile tự ánh xạ sang `1004` / `1003`).
  - Client cố gửi `role: "DOCTOR"` hoặc `"ADMIN"` vào `/api/v1/auth/signup`: từ chối bằng `SLIDE_FORBIDDEN` (`"1009"`, HTTP `403`) để chống leo thang đặc quyền.

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `src/main/java/com/example/drmayday/common/exception/ErrorCode.java` | `ErrorCode` | Sửa | Bổ sung các hằng Slide `1008`, `1009`, `1010`, `9994`; giữ nguyên toàn bộ hằng hiện hữu |
| `src/main/java/com/example/drmayday/features/auth/dto/SignupRequest.java` | `SignupRequest` | Tạo mới | DTO nhận `{ phone, email, password, confirm_password, full_name, role }` |
| `src/main/java/com/example/drmayday/features/auth/controller/AuthController.java` | `AuthController#signup` | Sửa | Thêm `@PostMapping("/signup")` trả `201 Created` + `BaseResponse.created(LoginResponse)` |
| `src/main/java/com/example/drmayday/features/auth/service/AuthService.java` | `AuthService#signup` | Sửa | Khai báo chữ ký `LoginResponse signup(SignupRequest request)` |
| `src/main/java/com/example/drmayday/features/auth/service/impl/AuthServiceImpl.java` | `AuthServiceImpl#signup` | Sửa | Tiêm thêm `PersonRepository`, `PatientRepository`, `RoleRepository` để khởi tạo đồng bộ và phát JWT |
| `src/test/java/com/example/drmayday/features/auth/controller/AuthControllerTest.java` | `AuthControllerTest` | Test (sửa) | Bổ sung test `POST /api/v1/auth/signup` (201, 400/2004, 409/1010, 403/1009) |
| `src/test/java/com/example/drmayday/features/auth/service/impl/AuthServiceImplTest.java` | `AuthServiceImplTest` | Test (sửa) | Bổ sung unit test transaction tạo `Person` + `Patient` + `UserAccount` + JWT và cập nhật constructor mock |
| `src/main/java/com/example/drmayday/features/auth/dto/LoginResponse.java` | `LoginResponse`, `UserInfo` | Chỉ đọc | Tái sử dụng nguyên vẹn cấu trúc trả token và thông tin user |
| `src/main/java/com/example/drmayday/features/security/SecurityConfig.java` | `SecurityConfig` | Chỉ đọc | Xác nhận `/api/v1/auth/**` đã `permitAll()` |

- **State / Type / API / Event contract:**
  - Request `POST /api/v1/auth/signup`: `{ "phone": "0987654321", "email": "optional@mail.com", "password": "Password@123", "confirm_password": "Password@123", "full_name": "Nguyễn Văn B", "role": "PATIENT" }`
  - Response `201 Created`: `{ "code": "1001", "message": "Tạo thành công", "data": { "access_token": "<jwt>", "token_type": "Bearer", "expires_in": 3600, "user": { "user_id": 10, "person_id": 10, "username": "0987654321", "full_name": "Nguyễn Văn B", "phone_number": "0987654321", "role_id": 4, "role_name": "benh_nhan", "is_active": true } } }`
- **Tài liệu nền cần tuân thủ:** `../DrMayDayMobile/docs/BACKEND_SWITCH_CHECKLIST.md` (mục `signup`), `../DrMayDayMobile/src/contracts/auth.contract.ts`, `../DrMayDayMobile/src/features/auth/api/authMapper.ts`, `../DrMayDayMobile/src/core/api/errorCodes.ts`.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:** Không có — sẵn sàng chạy ngay ở Wave 1.
- **Bàn giao cho `blocks`:**
  - [./05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md) — Cung cấp các hằng mã lỗi chuẩn Slide trong `ErrorCode.java` (`SLIDE_CONFLICT`, `SLIDE_FORBIDDEN`, `SLIDE_NOT_FOUND`) và quy ước xử lý `Person`/`Patient` theo số điện thoại.
  - [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) — Tái sử dụng `SLIDE_FORBIDDEN("1009")` và `SLIDE_CONFLICT("1010")` cho kiểm tra `assigned_doctor_id` và trạng thái ca khám.
- **Lưu ý chồng lấn (Overlap):** `ErrorCode.java` do task `01` độc quyền sở hữu trong Wave 1 (`02` chỉ đọc). Tuyệt đối không sửa đổi mã số của các hằng `ErrorCode` cũ đang được kiểm thử ở `AdminControllerTest` hay `GlobalExceptionHandlerTest`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Không sửa đổi các luồng `/login`, `/logout`, `/forgot-password`, `/reset-password`, `/change-password` hiện đã chạy ổn định với `USE_MOCK.auth = false`.
- Không sửa `sql/init.sql` (thuộc quyền sở hữu của [./02-media-image-attachments-compat.md](./02-media-image-attachments-compat.md) trong Wave 1; bảng `nguoi`, `benhnhan`, `taikhoan` hiện không lưu cột `email`, nên trường `email` tùy chọn trên `SignupRequest` chỉ nhận không báo lỗi và không mở rộng bảng).
- Không chạm vào bất kỳ file nào bên trong `DrMayDayMobile`.
- Không mở rộng refactor ngoài vùng `files_owned`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `POST /api/v1/auth/signup` với SĐT 10 số mới, `full_name`, `password` hợp lệ trả HTTP `201`, `code = "1001"`, sinh đủ bản ghi `Person` + `Patient` + `UserAccount` (`role = benh_nhan`) và trả JWT đăng nhập dùng được ngay cho `/api/v1/profile/person` & `/api/v1/profile/patient`.
- [ ] Đăng ký trùng SĐT tài khoản đã tồn tại trả HTTP `409` với `code = "1010"`; gửi `confirm_password` lệch trả HTTP `400` (`code = "2003"`); gửi `role = "DOCTOR"`/`"ADMIN"` trả HTTP `403` (`code = "1009"`).
- [ ] Toàn bộ test cũ của `AuthServiceImplTest` và `AuthControllerTest` được cập nhật constructor/mock tương ứng và pass 100%, không làm gãy bất kỳ test module khác.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=AuthControllerTest,AuthServiceImplTest,GlobalExceptionHandlerTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng (sau khi merge lên `main`, có thể smoke test đổi `USE_MOCK.signup = false` trên Mobile theo kịch bản mục 4.1 của `BACKEND_SWITCH_CHECKLIST.md`).

## 7. Điểm mở đầu cho `combo-adjust`

- Đọc `AuthServiceImplTest.java` và `AuthControllerTest.java` trước để nắm cách khởi tạo `AuthServiceImpl` (lưu ý khi thêm `PersonRepository`, `PatientRepository`, `RoleRepository` vào constructor của `AuthServiceImpl`, các unit test khởi tạo thủ công trong `AuthServiceImplTest` sẽ fail có chủ đích cho đến khi cập nhật mock).
- 2 điểm cần chốt nhanh ở pha `grilling` của `combo-adjust`:
  1. Khi `PersonRepository.findByPhoneNumber(phone)` tìm thấy một bản ghi `Person` đã được Bác sĩ tạo hồ sơ `Patient` trước đó nhưng **chưa có `UserAccount`**, hệ thống sẽ gắn tài khoản mới vào hồ sơ `Person`/`Patient` sẵn có hay báo xung đột `1010`? (Gợi ý mặc định: nếu chưa có `UserAccount` thì gắn vào `Person` hiện có và đảm bảo có `Patient`, giúp bệnh nhân tự đăng ký sau khi khám tại quầy).
  2. Quy tắc độ dài tối thiểu mật khẩu khi `signup` đồng bộ như thế nào với `ChangePasswordRequest` và `ResetPasswordRequest` hiện tại?
