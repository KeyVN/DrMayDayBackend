---
type: dispatch-index
batch: 2026-12-01-disable-use-mock
created: "2026-12-01"
repo_base_branch: main
pr_target_branch: main
branch_strategy: per-task-pr
export_mode: full
backlog_items: 11
total_briefs: 11
exported_briefs: 11
planned_briefs: 0
waves: 5
status: in-progress
---

# Dispatch Index: Lộ trình hoàn thiện DrMayDayBackend để tắt dần 11 cờ USE_MOCK trên DrMayDayMobile

## 1. Bối cảnh & Quy chuẩn Repo

Đợt điều phối này lấy `DrMayDayMobile` (`src/contracts/*.ts`, `src/features/**/api/*Repository.ts`, `src/core/api/errorCodes.ts`) làm chuẩn hợp đồng API tuyệt đối (không sửa code Mobile) để chỉnh sửa route/DTO trên các Controller đã có, xây mới các module còn thiếu và triển khai kiến trúc **Hybrid Dynamic Form + Subtype/Visit Bridge** đã chốt tại Epic `03` trên `DrMayDayBackend`. Mục tiêu là tắt tuần tự toàn bộ các cờ `USE_MOCK` theo đúng thứ tự phụ thuộc dữ liệu và khóa ngoại PostgreSQL 16 mà không làm gãy 514+ unit/controller test hiện hữu của Backend.

- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md`, `docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql`, `docs/epic/TICKETS.md`, `docs/epic/HANDOFF.md`, `sql/init.sql`, `../DrMayDayMobile/GLOSSARY.md`, `../DrMayDayMobile/docs/BACKEND_SWITCH_CHECKLIST.md`
- **Trạng thái Git lúc Resume Dispatch:** Nhánh gốc `main` sạch 100%, toàn bộ Wave 1 (`01`, `02`, `03`) đã merge vào `main`; `.worktrees/` và `worktrees/` đã được khai báo trong `.gitignore`.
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
| [x] | [04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) | Xây mới module Dynamic Form 4 tầng (`/api/v1/templates*`, `/sections/:id/questions`, `/answer-images*`) + áp DDL tổng (`USE_MOCK.template`) | P0 | `combo-feature` | M | [02](./02-media-image-attachments-compat.md), [03](./03-epic-dynamic-record-hybrid-bridge.md) | 2 | `feat/template-dynamic-form` |
| [x] | [05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md) | Xây mới `DoctorPatientController` (`GET/POST /api/v1/doctor/patients` — `docpat01/02`) trên `Person`/`Patient` (`USE_MOCK.doctor` phần 1) | P1 | `combo-feature` | M | [01](./01-auth-signup-and-slide-error-codes.md) | 2 | `feat/doctor-patients-api` |
| [x] | [06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) | Thi công Bridge Bệnh án động và Điều phối ca khám Bác sĩ (`classify*`, `POST/GET /medical-records*`, `summary`, `answers`, `claim`, `close`, `403 → 1009`) (`USE_MOCK.medicalRecord` + `USE_MOCK.doctor` phần 2) | P0 | `combo-feature` | L | [01](./01-auth-signup-and-slide-error-codes.md), [03](./03-epic-dynamic-record-hybrid-bridge.md), [04](./04-template-dynamic-form-and-ddl.md) | 3 | `feat/medical-record-dynamic-bridge` |
| [x] | [07-uas7-slide-routes-and-dto.md](./07-uas7-slide-routes-and-dto.md) | Điều chỉnh route `/api/v1/uas7/*`, trả `200 { eligible: false }` và chuẩn hóa DTO `hss7`/`iss7`/`note` (`USE_MOCK.uas7`) | P1 | `combo-adjust` | S | [03](./03-epic-dynamic-record-hybrid-bridge.md), [04](./04-template-dynamic-form-and-ddl.md) | 3 | `feat/uas7-slide-compat` |
| [x] | [08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) | Điều chỉnh Tầng 1 `/api/v1/lesions` (`mr-active-001`) và xây mới Tầng 2–3 `/api/v1/lesion-locations*`, `/api/v1/lesion-photos*` (`USE_MOCK.lesion`) | P1 | `combo-feature` | M | [02](./02-media-image-attachments-compat.md), [04](./04-template-dynamic-form-and-ddl.md), [06](./06-medical-record-and-doctor-case-bridge.md) | 4 | `feat/lesion-three-tier-api` |
| [x] | [09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) | Điều chỉnh `PrescriptionController` (`GET .../medical-record/:id`, DTO `frequency`/`instruction`, tự gắn `phienkham`) (`USE_MOCK.clinical` phần 1) | P1 | `combo-adjust` | M | [04](./04-template-dynamic-form-and-ddl.md), [06](./06-medical-record-and-doctor-case-bridge.md) | 4 | `feat/prescription-slide-compat` |
| [x] | [10-lab-request-module.md](./10-lab-request-module.md) | Xây mới `LabRequestController` (`/api/v1/lab-requests*`, `PUT .../items/:id/result` + `LabResultRecordedEvent`) tách biệt `LabResultController` (`USE_MOCK.clinical` phần 2) | P1 | `combo-feature` | M | [04](./04-template-dynamic-form-and-ddl.md), [06](./06-medical-record-and-doctor-case-bridge.md) | 4 | `feat/lab-request-module` |
| [ ] | [11-notifications-and-device-tokens.md](./11-notifications-and-device-tokens.md) | Xây mới module Thông báo & FCM Token (`/api/v1/device-tokens`, `/api/v1/notifications*` + listener `patient_lab:`) (`USE_MOCK.notifications`) | P2 | `combo-feature` | M | [10](./10-lab-request-module.md) | 5 | `feat/notifications-fcm-inbox` |

### Các mục đã loại trừ / gộp / thủ công (Không xuất file)

- **Drop / Hoãn (`USE_MOCK.notificationSettings`):** Đồng bộ cài đặt thông báo `user_notification_settings` — Toàn bộ `DrMayDayMobile/src` hiện có 0 caller đọc `USE_MOCK.notificationSettings` (màn hình Cài đặt thông báo ghi thẳng vào MMKV cục bộ tại `notificationSettingsStore.ts`). Do giữ nguyên Mobile làm chuẩn, hoãn xây API này trên Backend; cờ `USE_MOCK.notificationSettings` có thể chuyển sang `false` ngay mà không phát sinh gọi mạng.
- **Manual / Ngoài repo (`USE_MOCK.aiPredict`):** Dịch vụ AI Predict (`POST http://host:8000/predict`, multipart field `image`, trả `{ hives_count, local_auas, annotated_url }`, timeout cứng `5000ms`) — Vận hành độc lập tại `AI_PREDICT_BASE_URL` ngoài Spring Boot (`:8080`), không đi qua JWT interceptor của `DrMayDayBackend`. Nhóm vận hành khởi chạy container/service AI riêng ở cổng `8000` trước khi chuyển `USE_MOCK.aiPredict` sang `false`.

## 3. Sơ đồ Phụ thuộc

```mermaid
flowchart LR
  T01["01: Auth Signup & Slide ErrorCodes (done)"] --> T05["05: Doctor Patients API"]
  T01 --> T06["06: MedicalRecord & Doctor Case Bridge"]
  T02["02: Media Image Attachments (done)"] --> T04["04: Template 4-tier & DDL"]
  T02 --> T08["08: Lesion 3-tier API"]
  T03["03: Epic Hybrid Record Bridge (done)"] --> T04
  T03 --> T06
  T03 --> T07["07: UAS7 Slide Routes & DTO"]
  T04 --> T06
  T04 --> T07
  T04 --> T08
  T04 --> T09["09: Prescription Slide Adapter"]
  T04 --> T10["10: Lab Request Module"]
  T06 --> T08
  T06 --> T09
  T06 --> T10
  T10 --> T11["11: Notifications & Device Tokens"]
```

## 4. Lộ trình Thực thi theo Wave

- **Chuẩn bị trước khi mở worktree Wave 2:**
  - Commit bộ brief cập nhật trong `docs/dispatch/2026-12-01-disable-use-mock/` lên nhánh `main` của `DrMayDayBackend` trước khi mở các worktree song song để mọi worktree đều thấy đầy đủ 11 brief và giữ đường dẫn tương đối `./` sống.
  - `.worktrees/` và `worktrees/` đã có sẵn trong `.gitignore`; chỉ đánh dấu `[x]` trên `00-INDEX.md` tại nhánh `main` sau khi merge từng nhánh và dọn worktree bằng `git worktree remove`.
- **Wave 1 (Đã hoàn tất trên `main`):**
  - [01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md), [02-media-image-attachments-compat.md](./02-media-image-attachments-compat.md) và [03-epic-dynamic-record-hybrid-bridge.md](./03-epic-dynamic-record-hybrid-bridge.md) đã hoàn tất và merge → tắt được **`USE_MOCK.signup = false`** và **`USE_MOCK.media = false`** (cùng `USE_MOCK.notificationSettings = false` no-op).
- **Wave 2 (Sẵn sàng chạy ngay — Song song an toàn bằng `using-git-worktrees`):**
  - [04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) (`combo-feature`) và [05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md) (`combo-feature`): `files_owned` rời nhau tuyệt đối (`04` sở hữu `sql/init.sql`, `DatabaseSeeder`, `FormTemplate*`, `AnswerImage*`, `features/template/**`; `05` sở hữu `PatientRepository` và `features/doctor/**`).
  - **Cổng qua Wave 3:** Merge cả `04` và `05` vào `main`, dọn worktree, tích `[x]` và chạy `.\mvnw.cmd test` xanh → tắt được **`USE_MOCK.template = false`**.
- **Wave 3 (Sau khi `04` merge — Song song an toàn bằng `using-git-worktrees`):**
  - [06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) (`combo-feature`) và [07-uas7-slide-routes-and-dto.md](./07-uas7-slide-routes-and-dto.md) (`combo-adjust`): `files_owned` rời nhau tuyệt đối.
  - **Cổng qua Wave 4:** Sau khi merge `06` và `07` vào `main` (cùng `05` từ Wave 2) → tắt đồng thời **`USE_MOCK.medicalRecord = false`**, **`USE_MOCK.doctor = false`** và **`USE_MOCK.uas7 = false`**.
- **Wave 4 (Sau khi `06` merge — 3 nhánh song song an toàn bằng `using-git-worktrees`):**
  - [08-lesion-three-tier-tracking.md](./08-lesion-three-tier-tracking.md) (`combo-feature`), [09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) (`combo-adjust`) và [10-lab-request-module.md](./10-lab-request-module.md) (`combo-feature`): `files_owned` tách rời hoàn toàn giữa 3 cụm `lesion`, `prescription` và `labrequest`/`LabResultServiceImpl`.
  - **Cổng qua Wave 5:** Sau khi merge `08`, `09`, `10` vào `main` → tắt **`USE_MOCK.lesion = false`** và **`USE_MOCK.clinical = false`**.
- **Wave 5 (Sau khi `10` merge — 1 nhánh đơn):**
  - [11-notifications-and-device-tokens.md](./11-notifications-and-device-tokens.md) (`combo-feature`) chạy trên nhánh `feat/notifications-fcm-inbox` → sau khi merge vào `main`, tắt **`USE_MOCK.notifications = false`** (còn `USE_MOCK.aiPredict = false` bật khi container AI cổng `:8000` sẵn sàng).

## 5. Bản đồ Vùng File / State Dùng Chung (Overlap Map)

| File / Vùng State | Loại | Các Task chạm tới (theo Wave) | Rủi ro & Cách giải quyết xung đột |
| :--- | :---: | :--- | :--- |
| `sql/init.sql` | **Hard** | [02](./02-media-image-attachments-compat.md) (Wave 1, done) → [04](./04-template-dynamic-form-and-ddl.md) (Wave 2) → [06](./06-medical-record-and-doctor-case-bridge.md)..[11](./11-notifications-and-device-tokens.md) (Wave 3–5 chỉ đọc) | Tách nối tiếp theo Wave: mục `04` tích hợp một lần duy nhất toàn bộ `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` ở Wave 2; các nhánh song song Wave 3–5 tuyệt đối không sửa lại `sql/init.sql` |
| `src/main/java/com/example/drmayday/common/exception/ErrorCode.java` | **Hard** | [01](./01-auth-signup-and-slide-error-codes.md) (Wave 1, done) → [04](./04-template-dynamic-form-and-ddl.md)..[11](./11-notifications-and-device-tokens.md) (Wave 2–5 chỉ đọc) | Bộ hằng mã lỗi chuẩn Slide (`1008`, `1009`, `1010`, `9994`) đã có sẵn trên `main`; các Wave 2–5 chỉ đọc mà không sửa đổi `ErrorCode.java` |
| `MedicalRecord.java`, `MedicalRecordRepository.java`, `ExamService.java`, `UserAccountRepository.java` | **Hard** | [06](./06-medical-record-and-doctor-case-bridge.md) (Wave 3) → [08](./08-lesion-three-tier-tracking.md), [09](./09-prescription-slide-adapter.md), [10](./10-lab-request-module.md), [11](./11-notifications-and-device-tokens.md) (Wave 4–5 chỉ đọc) | Mục `06` mở sẵn đầy đủ các hàm cầu nối (`findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc`, `ensurePrimaryVisitBridge`, `findByPerson_PersonId`) ở Wave 3 để Wave 4–5 tái sử dụng chỉ đọc |
| `src/main/java/com/example/drmayday/features/admin/config/DatabaseSeeder.java` | **Hard** | [04](./04-template-dynamic-form-and-ddl.md) (Wave 2) | Chỉ mục `04` cập nhật seed biểu mẫu động ở Wave 2 |
| `pom.xml` & `src/main/resources/application.yml` | **Hard** | [11](./11-notifications-and-device-tokens.md) (Wave 5) | Chỉ mục `11` chạm ở Wave cuối cùng (đứng một mình) |

## 6. Cách kích hoạt nhanh cho phiên chat mới

Sau khi commit bộ file điều phối lên `main`, mở phiên chat mới sạch context tại repo `d:\DrMayDay\DrMayDayBackend` (nhánh nền `main`) và gửi 1 dòng cho từng nhánh Wave 2:

> `Đọc và thực thi theo docs/dispatch/2026-12-01-disable-use-mock/04-template-dynamic-form-and-ddl.md`
>
> `Đọc và thực thi theo docs/dispatch/2026-12-01-disable-use-mock/05-doctor-patients-search-and-create.md`
