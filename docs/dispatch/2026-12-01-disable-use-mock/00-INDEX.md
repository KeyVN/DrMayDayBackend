---
type: dispatch-index
batch: 2026-12-01-disable-use-mock
created: "2026-12-01"
repo_base_branch: main
pr_target_branch: main
branch_strategy: per-task-pr
export_mode: incremental
backlog_items: 11
total_briefs: 11
exported_briefs: 4
planned_briefs: 7
waves: 5
status: ready
---

# Dispatch Index: Lộ trình hoàn thiện DrMayDayBackend để tắt dần 11 cờ USE_MOCK trên DrMayDayMobile

## 1. Bối cảnh & Quy chuẩn Repo

Đợt điều phối này lấy `DrMayDayMobile` (`src/contracts/*.ts`, `src/features/**/api/*Repository.ts`, `src/core/api/errorCodes.ts`) làm chuẩn hợp đồng API tuyệt đối (không sửa code Mobile) để chỉnh sửa route/DTO trên các Controller đã có, xây mới các module còn thiếu và giải quyết độ lệch kiến trúc Dynamic Form vs. bảng cứng `MedicalRecord` trên `DrMayDayBackend`. Mục tiêu là tắt tuần tự toàn bộ các cờ `USE_MOCK` theo đúng thứ tự phụ thuộc dữ liệu và khóa ngoại PostgreSQL mà không làm gãy bộ unit/controller test hiện hữu của Backend.

- **Tài liệu nền cần tuân thủ:** `../DrMayDayMobile/GLOSSARY.md`, `../DrMayDayMobile/docs/BACKEND_SWITCH_CHECKLIST.md`, `../DrMayDayMobile/docs/adr/0002-slide-apis-contract-with-per-module-mock.md`, `../DrMayDayMobile/docs/adr/0005-dynamic-form-engine-and-zod-coercion.md`, `../DrMayDayMobile/docs/adr/0006-two-step-media-upload-and-ai-fallback.md`, `sql/init.sql`
- **Trạng thái Git lúc khảo sát:** Nhánh gốc `main`, working tree của `DrMayDayBackend` sạch 100%, `.worktrees/` và `worktrees/` đã được khai báo sẵn trong `.gitignore` (dòng 79).
- **Chiến lược nhánh (`branch_strategy`):** `per-task-pr` — mỗi brief tạo nhánh tính năng riêng từ `main`, tự review và merge vào `main` trước khi mở Wave kế tiếp.
- **Lệnh kiểm chứng chuẩn** *(từ `pom.xml` — Java 25, Spring Boot 4.2.0)*:
  - **Test:** `.\mvnw.cmd test`
  - **Typecheck:** `.\mvnw.cmd test-compile`
  - **Lint:** `Không áp dụng`
  - **Build:** `.\mvnw.cmd package -DskipTests`

## 2. Bảng Điều phối & Theo dõi Tiến độ

| Trạng thái | File | Đầu việc | Ưu tiên | Skill / Combo (+ Bổ trợ) | Cỡ | Phụ thuộc | Wave | Nhánh Git gợi ý |
| :--- | :--- | :--- | :---: | :--- | :---: | :--- | :---: | :--- |
| [x] | [01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md) | Mở `POST /api/v1/auth/signup` và bổ sung hằng mã lỗi chuẩn Slide (`1008/1009/1010/9994`) (`USE_MOCK.signup`) | P0 | `combo-adjust` | S | Không có | 1 | `feat/auth-signup-slide-errors` |
| [x] | [02-media-image-attachments-compat.md](./02-media-image-attachments-compat.md) | Chuẩn hóa `/api/v1/image-attachments/*`, DTO `file_url`, trần 10MB và cho phép `tepdinhkem.ma_ho_so` NULL (`USE_MOCK.media`) | P0 | `combo-adjust` | M | Không có | 1 | `feat/media-image-attachments-compat` |
| [x] | [03-epic-dynamic-record-hybrid-bridge.md](./03-epic-dynamic-record-hybrid-bridge.md) | Thiết kế kiến trúc ADR Hybrid Dynamic Form + Subtype/Visit Bridge và gói DDL tổng cho Wave 2–5 | P0 | `combo-epic` | L | Không có | 1 | `docs/epic-dynamic-record-bridge` |
| [ ] | `04-template-dynamic-form-and-ddl.md` *(planned)* | Xây mới module Dynamic Form 4 tầng (`/api/v1/templates*`, `/sections/:id/questions`, `/answer-images*`) + áp DDL tổng (`USE_MOCK.template`) | P0 | `combo-feature` | M | [02](./02-media-image-attachments-compat.md), [03](./03-epic-dynamic-record-hybrid-bridge.md) | 2 | `feat/template-dynamic-form` |
| [ ] | [05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md) | Xây mới `DoctorPatientController` (`GET/POST /api/v1/doctor/patients` — `docpat01/02`) trên `Person`/`Patient` (`USE_MOCK.doctor` phần 1) | P1 | `combo-feature` | M | [01](./01-auth-signup-and-slide-error-codes.md) | 2 | `feat/doctor-patients-api` |
| [ ] | `06-medical-record-and-doctor-case-bridge.md` *(planned)* | Thi công Bridge Bệnh án động và Điều phối ca khám Bác sĩ (`classify*`, `POST/GET /medical-records*`, `summary`, `answers`, `claim`, `close`) (`USE_MOCK.medicalRecord` + `USE_MOCK.doctor` phần 2) | P0 | `combo-feature` | L | [01](./01-auth-signup-and-slide-error-codes.md), [03](./03-epic-dynamic-record-hybrid-bridge.md), `04` *(planned)* | 3 | `feat/medical-record-dynamic-bridge` |
| [ ] | `07-uas7-slide-routes-and-dto.md` *(planned)* | Điều chỉnh route `/api/v1/uas7/*`, trả `200 { eligible: false }` và chuẩn hóa DTO `hss7`/`iss7`/`note` (`USE_MOCK.uas7`) | P1 | `combo-adjust` | S | [03](./03-epic-dynamic-record-hybrid-bridge.md), `04` *(planned)* | 3 | `feat/uas7-slide-compat` |
| [ ] | `08-lesion-three-tier-tracking.md` *(planned)* | Điều chỉnh Tầng 1 `/api/v1/lesions` và xây mới Tầng 2–3 `/api/v1/lesion-locations*`, `/api/v1/lesion-photos*` (`USE_MOCK.lesion`) | P1 | `combo-feature` | M | [02](./02-media-image-attachments-compat.md), `04` *(planned)*, `06` *(planned)* | 4 | `feat/lesion-three-tier-api` |
| [ ] | `09-prescription-slide-adapter.md` *(planned)* | Điều chỉnh `PrescriptionController` (`GET .../medical-record/:id`, DTO `frequency`/`instruction`, tự gắn `phienkham`) (`USE_MOCK.clinical` phần 1) | P1 | `combo-adjust` | M | `04` *(planned)*, `06` *(planned)* | 4 | `feat/prescription-slide-compat` |
| [ ] | `10-lab-request-module.md` *(planned)* | Xây mới `LabRequestController` (`/api/v1/lab-requests*`, `PUT .../items/:id/result`) tách biệt `LabResultController` bảng cứng (`USE_MOCK.clinical` phần 2) | P1 | `combo-feature` | M | `04` *(planned)*, `06` *(planned)* | 4 | `feat/lab-request-module` |
| [ ] | `11-notifications-and-device-tokens.md` *(planned)* | Xây mới module Thông báo & FCM Token (`/api/v1/device-tokens`, `/api/v1/notifications*` + trigger kết quả XN) (`USE_MOCK.notifications`) | P2 | `combo-feature` | M | `10` *(planned)* | 5 | `feat/notifications-fcm-inbox` |

### Các mục đã loại trừ / gộp / thủ công (Không xuất file)

- **Drop / Hoãn (`USE_MOCK.notificationSettings`):** Đồng bộ cài đặt thông báo `user_notification_settings` — Toàn bộ `DrMayDayMobile/src` hiện có 0 caller đọc `USE_MOCK.notificationSettings` (màn hình Cài đặt thông báo ghi thẳng vào MMKV cục bộ tại `notificationSettingsStore.ts`). Do giữ nguyên Mobile làm chuẩn, hoãn xây API này trên Backend; cờ `USE_MOCK.notificationSettings` có thể chuyển sang `false` ngay mà không phát sinh gọi mạng.
- **Manual / Ngoài repo (`USE_MOCK.aiPredict`):** Dịch vụ AI Predict (`POST http://<host>:8000/predict`, multipart field `image`, trả `{ hives_count, local_auas, annotated_url }`, timeout cứng `5000ms`) — Vận hành độc lập tại `AI_PREDICT_BASE_URL` ngoài Spring Boot (`:8080`), không đi qua JWT interceptor của `DrMayDayBackend`. Nhóm vận hành khởi chạy container/service AI riêng ở cổng `8000` trước khi chuyển `USE_MOCK.aiPredict` sang `false`.

## 3. Sơ đồ Phụ thuộc

```mermaid
flowchart LR
  T01["01: Auth Signup & Slide ErrorCodes"] --> T05["05: Doctor Patients API"]
  T01 --> T06["06: MedicalRecord & Doctor Case Bridge (planned)"]
  T02["02: Media Image Attachments"] --> T04["04: Template 4-tier & DDL (planned)"]
  T02 --> T08["08: Lesion 3-tier API (planned)"]
  T03["03: Epic Hybrid Record Bridge"] --> T04
  T03 --> T06
  T03 --> T07["07: UAS7 Slide Routes & DTO (planned)"]
  T04 --> T06
  T04 --> T07
  T04 --> T08
  T04 --> T09["09: Prescription Slide Adapter (planned)"]
  T04 --> T10["10: Lab Request Module (planned)"]
  T06 --> T08
  T06 --> T09
  T06 --> T10
  T10 --> T11["11: Notifications & Device Tokens (planned)"]
```

## 4. Lộ trình Thực thi theo Wave

- **Chuẩn bị trước Wave 1:**
  - Commit thư mục `docs/dispatch/2026-12-01-disable-use-mock/` lên nhánh `main` của `DrMayDayBackend` trước khi mở các worktree song song để mọi worktree đều thấy bộ brief và giữ đường dẫn tương đối hoạt động.
  - `.worktrees/` và `worktrees/` đã có sẵn trong `.gitignore`; chỉ đánh dấu `[x]` trên `00-INDEX.md` tại nhánh `main` sau khi merge từng PR và dọn worktree.
- **Wave 1 (Chạy được ngay — Song song an toàn bằng `using-git-worktrees`):**
  - [01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md) (`combo-adjust`), [02-media-image-attachments-compat.md](./02-media-image-attachments-compat.md) (`combo-adjust`) và [03-epic-dynamic-record-hybrid-bridge.md](./03-epic-dynamic-record-hybrid-bridge.md) (`combo-epic`): `files_owned` rời nhau tuyệt đối; mỗi phiên mở 1 git worktree độc lập từ `main`.
  - **Cổng qua Wave 2 & Cờ tắt được ngay:** Sau khi merge Wave 1 và `.\mvnw.cmd test` xanh, tắt được **`USE_MOCK.signup = false`** và **`USE_MOCK.media = false`** (cùng `USE_MOCK.notificationSettings = false` no-op).
- **Wave 2 (Sau khi Wave 1 merge):**
  - [05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md) (`combo-feature`): đã xuất sẵn, có thể chạy ngay sau khi [01](./01-auth-signup-and-slide-error-codes.md) merge vào `main` (chưa tắt `USE_MOCK.doctor` cho tới khi xong mục `06` ở Wave 3).
  - `04-template-dynamic-form-and-ddl.md` *(planned)*: kích hoạt **Resume Dispatch** sau khi [02](./02-media-image-attachments-compat.md) và [03](./03-epic-dynamic-record-hybrid-bridge.md) hoàn tất để xuất brief chi tiết theo đúng ADR/DDL đã chốt → hoàn thành Wave 2 tắt được **`USE_MOCK.template = false`**.
- **Wave 3 → Wave 5 (Resume Dispatch):** Gọi lại `combo-dispatch` trỏ vào `00-INDEX.md` này sau mỗi cột mốc kiến trúc để đồng bộ YAML `status` và xuất tiếp:
  - **Sau Wave 3 (`06`, `07`):** Tắt đồng thời **`USE_MOCK.medicalRecord = false`**, **`USE_MOCK.doctor = false`** và **`USE_MOCK.uas7 = false`**.
  - **Sau Wave 4 (`08`, `09`, `10`):** Tắt **`USE_MOCK.lesion = false`** và **`USE_MOCK.clinical = false`**.
  - **Sau Wave 5 (`11`):** Tắt **`USE_MOCK.notifications = false`** (còn `USE_MOCK.aiPredict = false` bật khi container AI `:8000` sẵn sàng).

## 5. Bản đồ Vùng File / State Dùng Chung (Overlap Map)

| File / Vùng State | Loại | Các Task chạm tới (theo Wave) | Rủi ro & Cách giải quyết xung đột |
| :--- | :---: | :--- | :--- |
| `sql/init.sql` | **Hard** | [02](./02-media-image-attachments-compat.md) (Wave 1) → `04` *(planned)* (Wave 2) | Tách nối tiếp theo Wave: Wave 1 chỉ mục `02` sửa `tepdinhkem.ma_ho_so` thành nullable; mục `03` (`combo-epic`) thiết kế gói DDL tổng ra `docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql`, và mục `04` áp dụng vào `sql/init.sql` ở Wave 2 để các nhánh song song Wave 3–4 không đụng lại DDL |
| `src/main/java/com/example/drmayday/common/exception/ErrorCode.java` | **Hard** | [01](./01-auth-signup-and-slide-error-codes.md) (Wave 1) → [05](./05-doctor-patients-search-and-create.md) / `06..11` *(planned)* (Wave 2–5 chỉ đọc hoặc append) | Mục `01` khởi tạo sẵn bộ hằng mã lỗi chuẩn Slide (`1008`, `1009`, `1010`, `9994`) ở Wave 1; các Wave sau tái sử dụng trực tiếp mà không sửa lại các mã lỗi cũ đang có test |
| `src/main/java/com/example/drmayday/features/admin/config/DatabaseSeeder.java` | **Hard** | `04` *(planned)* (Wave 2) | Chỉ mục `04` cập nhật seed mẫu biểu mẫu động ở Wave 2 |
| `pom.xml` | **Hard** | `11` *(planned)* (Wave 5) | Chỉ mục `11` chạm `pom.xml` ở Wave cuối nếu tích hợp Firebase Admin SDK |

## 6. Cách kích hoạt nhanh cho phiên chat mới

Mở phiên chat mới sạch context tại repo `d:\DrMayDay\DrMayDayBackend` (đúng nhánh nền `main`), rồi gửi 1 dòng:

> `Đọc và thực thi theo docs/dispatch/2026-12-01-disable-use-mock/01-auth-signup-and-slide-error-codes.md`
