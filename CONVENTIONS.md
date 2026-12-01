# Convention

Áp dụng cho toàn bộ repo. Code cũ chưa theo quy ước sẽ được sửa dần theo từng đợt.

## Quy ước code

- **Không tham chiếu API bằng số thứ tự** (ví dụ "API 71") trong code, comment, tên hay `@DisplayName` của test, và tài liệu, vì số thứ tự có thể thay đổi khi API design thay đổi. Dùng mã API trong đặc tả, ví dụ `PRESCRIPTIONS_CREATE_PRESCRIPTIONS`.
- **Ngôn ngữ:**
  - Code và comment dùng **tiếng Anh** (kể cả log message).
  - Chỉ các message và field trả về cho frontend mới dùng **tiếng Việt**.
- **Thông báo lỗi:** khi dùng `ErrorCode.INVALID_PARAMETER_VALUE` hoặc `ErrorCode` có thông báo chung chung, phải viết thông báo riêng để người dùng hiểu lỗi gì đã xảy ra.

```java
throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tên đăng nhập đã được sử dụng");
```

## Quy ước test

- Test đủ **tất cả các hàm** của service và **tất cả các API** của controller.
- Dùng `@Nested` để nhóm test theo hàm hoặc API.
- Dùng `@DisplayName` theo mẫu `[Happy/Unhappy/Alternate/Exception Path] Mô tả`. Phần mô tả viết tiếng Việt như ví dụ dưới.

```java
@Nested
@DisplayName("getProfile")
class GetProfile {

    @Test
    @DisplayName("[Happy Path] Trả về profile khi user_id tồn tại")
    void returnsProfile_whenUserExists() { ... }

    @Test
    @DisplayName("[Exception Path] Báo lỗi khi không tìm thấy UserAccount")
    void throws_whenUserAccountNotFound() { ... }
}
```

## Quy tắc nghiệp vụ

- Tìm người dùng hiện tại chỉ qua `UserAccount` theo `user_id`. Không thấy thì báo lỗi, không tìm tiếp bằng `Person` hay số điện thoại (số điện thoại có thể đã chuyển cho người khác).
- Không chuẩn hóa giới tính, vai trò, nghề nghiệp. Frontend gửi đúng giá trị tiếng Việt không dấu như database lưu, giá trị sai thì báo lỗi.
- `ADMIN_CREATE_USER`, `ADMIN_CREATE_PATIENT` và `ADMIN_CREATE_STAFF` là các API riêng, đều nhận `person_id`.
- Không API nào tự tạo `Patient` hay `Employee` với dữ liệu điền cho có.
