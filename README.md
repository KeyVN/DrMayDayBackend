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

## 3. Chạy Kiểm thử Tự động (Maven)

```bash
# Windows (PowerShell / CMD)
.\mvnw.cmd -B test

# macOS / Linux
./mvnw -B test
```

## 4. Biến môi trường chính (Production)

Xem thêm `.env.example` và `src/main/resources/application.yml`:
- `DB_URL`, `DB_USER`, `DB_PASSWORD`: kết nối PostgreSQL
- `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`: kết nối Redis
- `JWT_SECRET`: khóa ký JWT (bắt buộc thay thế giá trị mặc định trên Production)
- `FCM_ENABLED`: đặt `true` khi tích hợp Firebase Cloud Messaging thật
- `SPEEDSMS_API_TOKEN`: token gửi SMS OTP thật qua SpeedSMS
