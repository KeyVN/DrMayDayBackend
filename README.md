# DrMayDayBackend

Backend API (Spring Boot + PostgreSQL 16 + Redis 7) cho dự án **DrMayDay — IT4788**.

## 1. Khởi chạy nhanh bằng Docker Compose (Khuyến nghị)

Yêu cầu: **Docker Desktop** đang chạy.

```bash
# Khởi chạy lần đầu hoặc sau khi sửa mã nguồn
docker compose up -d --build

# Xóa sạch dữ liệu cũ và khởi tạo lại DB + DatabaseSeeder từ đầu
docker compose down -v && docker compose up -d --build
```

Sau khi container `drmayday-app` khởi động xong:
- **Backend API:** `http://localhost:8080` (Android Emulator truy cập qua `http://10.0.2.2:8080`)
- **Swagger UI / OpenAPI:** `http://localhost:8080/swagger-ui.html`
- **PostgreSQL:** `localhost:5433` (`drmayday` / `postgres` / `postgres`)
- **Redis:** `localhost:6379`

Xem log khởi động và kiểm tra `DatabaseSeeder`:

```bash
docker logs drmayday-app --tail 50
```

## 2. Tài khoản mẫu (`DatabaseSeeder`)

Khi khởi tạo DB sạch, `DatabaseSeeder` tự động tạo chi nhánh mặc định, biểu mẫu động 4 tầng (`tmpl-urticaria-v1`, `tmpl-urticaria-acute-v1`), câu hỏi phân loại và 3 tài khoản mẫu:

| Vai trò | Số điện thoại (`username`) | Mật khẩu | Ghi chú |
| :--- | :--- | :--- | :--- |
| **Quản trị viên (`admin`)** | `0900000001` | `Admin@123` | `Hệ thống Admin` |
| **Bác sĩ (`bac_si`)** | `0987654321` | `Doctor@123` | `Bác sĩ Nguyễn Văn B` |
| **Bệnh nhân (`benh_nhan`)** | `0912345678` | `Patient@123` | `Nguyễn Văn A` (kèm dữ liệu lâm sàng mẫu) |

## 3. Chạy Kiểm thử Tự động & Đóng gói (Maven)

```bash
# Windows (PowerShell / CMD)
.\mvnw.cmd -B test
.\mvnw.cmd -B package -DskipTests

# macOS / Linux
./mvnw -B test
./mvnw -B package -DskipTests
```

## 4. Tự động nâng cấp Schema DB Railway (`SchemaUpgradeRunner`)

Khi khởi động (`Order(HIGHEST_PRECEDENCE)`), `SchemaUpgradeRunner` tự động chạy các câu lệnh DDL idempotent (`IF NOT EXISTS`) khi `APP_SCHEMA_UPGRADE_ENABLED=true` (mặc định `true`) để nâng cấp an toàn PostgreSQL đang chạy trên Railway mà không mất dữ liệu (đồng bộ với `sql/migrations/2026-12-10-gap-remediation.sql`):
- Bổ sung cột `nguoi.email` và unique index `uq_nguoi_email_lower` (hỗ trợ đăng nhập & khôi phục mật khẩu bằng email).
- Tạo bảng `user_notification_settings` lưu cài đặt thông báo 2 chiều theo tài khoản.
- Tạo bảng `khoa` (Department) thuộc `chinhanh` và bổ sung khóa ngoại `phongkham.ma_khoa`.

## 5. Biến môi trường chính (Production / Railway)

Xem đầy đủ mẫu tại [`.env.example`](./.env.example) và [`src/main/resources/application.yml`](./src/main/resources/application.yml):

- **PostgreSQL & Redis:**
  - `DB_URL` (`SPRING_DATASOURCE_URL`), `DB_USER` (`SPRING_DATASOURCE_USERNAME`), `DB_PASSWORD` (`SPRING_DATASOURCE_PASSWORD`)
  - `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`
- **JWT & Bảo mật:**
  - `JWT_SECRET`: khóa ký JWT (>= 32 bytes, **bắt buộc** trên Production)
  - `JWT_ACCESS_EXP` (mặc định `3600000` ms), `JWT_REFRESH_EXP` (mặc định `604800000` ms)
- **Khởi tạo & Nâng cấp DB:**
  - `APP_SCHEMA_UPGRADE_ENABLED` (mặc định `true`): bật/tắt `SchemaUpgradeRunner`
  - `APP_SEED_ENABLED` (mặc định `false`): bật `DatabaseSeeder` khi cần nạp dữ liệu mẫu
- **Lưu trữ Media (`local` / `cloudinary`):**
  - `APP_STORAGE_PROVIDER`: đặt `local` (mặc định, dùng `STORAGE_UPLOAD_DIR`, `STORAGE_URL_PREFIX`, `STORAGE_SIGNED_URL_TTL_SECONDS`) hoặc `cloudinary`
  - Khi `APP_STORAGE_PROVIDER=cloudinary`: cấu hình `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `CLOUDINARY_FOLDER` (mặc định `drmayday/attachments`)
- **Firebase Cloud Messaging (FCM):**
  - `FCM_ENABLED` (mặc định `false`): đặt `true` khi gửi push thật qua `FirebasePushNotificationSender`
  - `FIREBASE_CREDENTIALS_JSON`: nội dung JSON (hoặc Base64) của Firebase Service Account
- **OTP Khôi phục mật khẩu (`SpeedSMS` / Email / Fallback):**
  - `PASSWORD_RESET_TOKEN_EXPIRATION_MINUTES` (mặc định `5`)
  - `APP_AUTH_OTP_FALLBACK_MODE` (mặc định `log`), `APP_AUTH_OTP_EXPOSE_DEV_CODE` (mặc định `false` — không lộ `dev_otp` trên Production)
  - `SPEEDSMS_API_URL`, `SPEEDSMS_API_TOKEN`, `SPEEDSMS_SMS_TYPE`, `SPEEDSMS_SENDER`, `SPEEDSMS_PASSWORD_RESET_MESSAGE`
  - `EMAIL_PROVIDER` (`brevo` mặc định, `resend`, hoặc `webhook` cho Google Apps Script), `EMAIL_API_KEY`, `EMAIL_WEBHOOK_URL`, `EMAIL_FROM`, `EMAIL_FROM_NAME` (gửi OTP qua HTTPS API không bị chặn cổng SMTP; ưu tiên gửi Email khi user khôi phục bằng Email; hỗ trợ fallback `spring.mail.host` + `JavaMailSender`; khi thiếu provider sẽ fallback log an toàn qua `FallbackOtpSender`)
- **Nhắc nhở UAS7 định kỳ (Cron):**
  - `APP_UAS7_REMINDER_ENABLED` (mặc định `true`)
  - `APP_UAS7_REMINDER_CRON` (mặc định `0 0 20 * * *` — 20:00 hằng ngày)
  - `APP_UAS7_REMINDER_ZONE` (mặc định `Asia/Ho_Chi_Minh`)
- **Logging:** `LOG_LEVEL` (mặc định `INFO`)
