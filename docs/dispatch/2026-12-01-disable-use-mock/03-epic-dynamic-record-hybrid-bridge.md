---
id: "03"
title: "Thiết kế kiến trúc ADR Hybrid Dynamic Form + Subtype/Visit Bridge và gói DDL tổng"
type: task-brief
wave: 1
size: L
status: done
primary_skill: combo-epic
supporting_skill: none
suggested_branch: docs/epic-dynamic-record-bridge
blocked_by: []
blocks:
  - ./04-template-dynamic-form-and-ddl.md
  - ./06-medical-record-and-doctor-case-bridge.md
  - ./07-uas7-slide-routes-and-dto.md
files_owned:
  - GLOSSARY.md
  - docs/adr/0001-hybrid-dynamic-record-bridge.md
  - docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md
  - docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql
  - docs/epic/TICKETS.md
  - docs/epic/HANDOFF.md
files_additive_hub: []
files_readonly:
  - sql/init.sql
  - src/main/java/com/example/drmayday/entity/MedicalRecord.java
  - src/main/java/com/example/drmayday/entity/AcuteUrticariaRecord.java
  - src/main/java/com/example/drmayday/entity/ChronicUrticariaRecord.java
  - src/main/java/com/example/drmayday/entity/MedicalVisit.java
  - src/main/java/com/example/drmayday/features/medicalrecord/controller/MedicalRecordController.java
  - src/main/java/com/example/drmayday/features/medicalrecord/controller/PatientMedicalRecordController.java
  - src/main/java/com/example/drmayday/features/medicalrecord/controller/ExamController.java
  - src/main/java/com/example/drmayday/features/medicalrecord/service/impl/MedicalRecordServiceImpl.java
  - src/main/java/com/example/drmayday/features/lab/controller/LabResultController.java
  - src/main/java/com/example/drmayday/features/prescription/controller/PrescriptionController.java
  - src/main/java/com/example/drmayday/features/uas7/service/impl/Uas7ServiceImpl.java
  - src/main/java/com/example/drmayday/features/lesion/service/impl/LesionEpisodeServiceImpl.java
  - src/main/java/com/example/drmayday/features/security/SecurityConfig.java
---

# 03: Thiết kế kiến trúc ADR Hybrid Dynamic Form + Subtype/Visit Bridge và gói DDL tổng

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-epic`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 1 chạy song song với `01-auth-signup-and-slide-error-codes.md` và `02-media-image-attachments-compat.md` — trước khi ghi tài liệu vào repo, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `docs/epic-dynamic-record-bridge` tách từ `main`**.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file tài liệu kiến trúc đã liệt kê trong `files_owned` (không sửa bất kỳ file `.java` hay `sql/init.sql` nào trong phiên thiết kế Epic này). Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `03` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở, sau đó chạy **Resume Dispatch** để xuất các brief thi công Wave 2–5.

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Chốt bản thiết kế kiến trúc toàn diện (`GLOSSARY.md`, ADR, đặc tả hợp đồng cầu nối `DYNAMIC_RECORD_BRIDGE_SPEC.md`, file thiết kế SQL `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` và danh sách ticket thi công) nhằm hóa giải triệt để mâu thuẫn giữa mô hình Dynamic Form của `DrMayDayMobile` và 12+ bảng lâm sàng cột cứng của `DrMayDayBackend`.
- **Yêu cầu gốc từ backlog:** Xử lý điểm lệch kiến trúc lớn giữa Dynamic Template vs. bảng cứng `MedicalRecord` (cùng ảnh hưởng dây chuyền tới `doctor`, `uas7`, `lesion`, `clinical`) mà không sửa code `DrMayDayMobile`.

## 2. Hiện trạng & Hành vi mục tiêu

- **Phạm vi vượt 1 phiên code thông thường (Lý do dùng `combo-epic`):**
  1. **Mâu thuẫn mô hình dữ liệu cốt lõi:** `DrMayDayMobile` tạo và đọc bệnh án qua cây biểu mẫu động 4 tầng (`Template -> Section -> Question -> Option`), mảng câu trả lời `answers[]` và bảng liên kết `answer_images`, kèm bước phân loại `classify-questions` / `classify`. Ngược lại, `DrMayDayBackend` lưu trữ trên `hosobenhan` có khóa ngoại 2 chiều `DEFERRABLE INITIALLY DEFERRED` bắt buộc tới `benhanmaydaycap` (`CAP`) hoặc `benhanmaydayman` (`MAN`), cùng `phienkham`, `tiensubanthan`, `hoancanhkhoiphatdiung`...
  2. **Đụng độ trực tiếp URL và Schema trên Controller hiện có:** `MedicalRecordController` đang mở `GET /api/v1/medical-records` (trả `content/number/size/totalElements`, chỉ cho `ADMIN`/`DOCTOR`) và `GET /api/v1/medical-records/{id}` (trả `{ record, diagnosis, selfHistory... }`), xung đột trực tiếp với Zod schema `PaginatedResponse<MedicalRecordSummary>` (`items/page/limit/total_records`) và `MedicalRecordDetail` (`{ id, patient_id, template_id, assigned_doctor_id, status, instructions, answers[] }`) mà Mobile gọi ở cùng URL!
  3. **Ràng buộc khóa ngoại dây chuyền sang các module khác:**
     - `nhatkyuashangngay` (`UAS7`) và `dottonthuongda` (`Lesion`) tham chiếu khóa ngoại tới `benhanmaydayman(ma_ho_so)` và kiểm tra `ck_dottonthuongda_hoancanh` / `ck_vitritonthuong_hoancanh` xung đột với chuỗi JSON `context_tags` của Mobile.
     - `donthuoc` (`Prescription`) bắt buộc `ma_phien_kham NOT NULL` tham chiếu `phienkham`, trong khi Mobile chỉ gửi `medical_record_id`; `chitietdonthuoc` thiếu cột `frequency` & `instruction`.
     - `ketquacanlamsang` (`LabResult`) là bảng 20+ cột số học cứng theo `phienkham`, không thể chứa mảng hạng mục tự do `LabRequest -> LabRequestItem` của Mobile.
     - `SecurityConfig.customAccessDeniedHandler` trả cứng mã `"3102"` khi HTTP `403`, bị Mobile map nhầm thành `'1010'` thay vì `'1009'`.
- **Mục tiêu thiết kế (To-Be):**
  - Chốt kiến trúc **Hybrid Dynamic Form + Subtype/Visit Bridge**: thêm các bảng biểu mẫu động & câu trả lời, mở rộng cột điều phối trên `hosobenhan`, tự động khởi tạo bản ghi cầu nối `CAP`/`MAN` khi tạo bệnh án và tự động đảm bảo `phienkham` khi Bác sĩ `claim` ca khám.
  - Chốt phương án giải quyết xung đột URL `GET /api/v1/medical-records` và `GET /api/v1/medical-records/{id}` sao cho vừa thỏa mãn Zod schema của Mobile vừa không phá vỡ `PatientMedicalRecordControllerTest` và các API chuyên khoa hiện có.
  - Xuất sẵn **1 gói DDL tổng hợp duy nhất** (`docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql`) cho toàn bộ bảng/cột bổ sung của Wave 2–5 (`form_templates*`, `hosobenhan` mở rộng, `uas7` note, `lesion` `context_tags`/`description`, `chitietdonthuoc` `frequency`/`instruction`, `lab_requests*`, `device_tokens`, `notifications`) để mục `04` áp vào `sql/init.sql` một lần duy nhất ở Wave 2, giúp các nhánh Wave 3–4 chạy song song không xung đột DDL.

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `GLOSSARY.md` | Từ điển miền nghiệp vụ Backend ↔ Mobile | Tạo mới | Chuẩn hóa ánh xạ thuật ngữ tiếng Anh chuẩn Slide vs. tên bảng tiếng Việt không dấu trong DB |
| `docs/adr/0001-hybrid-dynamic-record-bridge.md` | Quyết định kiến trúc (ADR) | Tạo mới | Chốt Hybrid Dynamic Form + Subtype/Visit Bridge, giải pháp đụng độ URL và xử lý mã lỗi 403/409 |
| `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` | Đặc tả kỹ thuật liên module | Tạo mới | Chi tiết ERD, quy tắc cầu nối `CAP`/`MAN` + `phienkham`, quy tắc phân quyền `assigned_doctor_id` |
| `docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql` | Thiết kế DDL tổng cho Wave 2–5 | Tạo mới | Bản thiết kế SQL đầy đủ để mục `04` tích hợp vào `sql/init.sql` ở Wave 2 |
| `docs/epic/TICKETS.md` | Phân rã ticket thi công | Tạo mới | Ranh giới chi tiết cho các mục `04`, `06`, `07`, `08`, `09`, `10`, `11` |
| `docs/epic/HANDOFF.md` | Tài liệu bàn giao sang Resume Dispatch | Tạo mới | Checklist kiểm tra chéo với các Zod schema bên `DrMayDayMobile` |
| `sql/init.sql` | Schema PostgreSQL hiện hữu | Chỉ đọc | Tham chiếu toàn bộ khóa ngoại `DEFERRABLE` và `CHECK` constraint (không sửa trực tiếp ở Wave 1) |
| `src/main/java/com/example/drmayday/features/medicalrecord/controller/MedicalRecordController.java` | `MedicalRecordController` | Chỉ đọc | Khảo sát điểm đụng độ `GET /api/v1/medical-records` và `GET /api/v1/medical-records/{id}` |
| `src/main/java/com/example/drmayday/features/security/SecurityConfig.java` | `SecurityConfig` | Chỉ đọc | Khảo sát `customAccessDeniedHandler` trả `"3102"` |

- **State / Type / API / Event contract:** Không sửa code thực thi trong task này; đầu ra là bộ hợp đồng chuẩn cho các endpoint `tmpl02/03`, `sec01`, `ques01`, `ansimg01/03/04`, `medrec01..08`, `medrec10/11/13`, `uas701/02/04`, `lesion*`, `rx01`, `lab01/02` khớp tuyệt đối với Zod schema của `DrMayDayMobile`.
- **Tài liệu nền cần tuân thủ:** `../DrMayDayMobile/GLOSSARY.md`, `../DrMayDayMobile/docs/BACKEND_SWITCH_CHECKLIST.md`, `../DrMayDayMobile/src/contracts/template.contract.ts`, `../DrMayDayMobile/src/contracts/medicalRecord.contract.ts`, `../DrMayDayMobile/src/contracts/clinical.contract.ts`, `../DrMayDayMobile/src/contracts/lesion.contract.ts`, `../DrMayDayMobile/src/contracts/uas7.contract.ts`.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:** Không có — sẵn sàng chạy ngay ở Wave 1.
- **Bàn giao cho `blocks`:**
  - [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — Nhận thiết kế bảng Dynamic Form 4 tầng, `answer_images`, dữ liệu seed mẫu phiếu khám và `CONSOLIDATED_MOBILE_COMPAT_DDL.sql`.
  - [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) — Nhận ADR giải quyết đụng độ route `/api/v1/medical-records*`, cơ chế tự sinh `benhanmaydaycap`/`benhanmaydayman` + `phienkham` và quy tắc `claim`/`close`.
  - [./07-uas7-slide-routes-and-dto.md](./07-uas7-slide-routes-and-dto.md) — Nhận quy ước xác định hồ sơ đang hoạt động (`eligible`) cho cả bệnh án tạo từ Dynamic Form.
- **Lưu ý chồng lấn (Overlap):** Không chạm vào `sql/init.sql` trong Wave 1 vì [./02-media-image-attachments-compat.md](./02-media-image-attachments-compat.md) đang sở hữu `sql/init.sql` để mở nullable cho `tepdinhkem.ma_ho_so` (bản `CONSOLIDATED_MOBILE_COMPAT_DDL.sql` cần tính sẵn trạng thái `tepdinhkem.ma_ho_so` đã nullable sau Wave 1).

## 5. Phạm vi Loại trừ (Out of Scope)

- Không viết hay chỉnh sửa code `.java`, test `.java` hoặc `sql/init.sql` trong phiên `combo-epic` này.
- Không thiết kế lại phần `signup` ([./01-auth-signup-and-slide-error-codes.md](./01-auth-signup-and-slide-error-codes.md)), `doctor/patients` ([./05-doctor-patients-search-and-create.md](./05-doctor-patients-search-and-create.md)), `notificationSettings` (đã Hoãn) hay `aiPredict` (Manual ngoài repo).
- Không sửa bất kỳ file nào của `DrMayDayMobile`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `GLOSSARY.md` và `docs/adr/0001-hybrid-dynamic-record-bridge.md` giải quyết rõ ràng 4 trục quyết định: (1) lưu trữ Dynamic Form + `answers[]`, (2) cầu nối tự động sang `benhanmaydaycap`/`benhanmaydayman` và `phienkham`, (3) phương án tương thích không phá vỡ test cũ trên `GET /api/v1/medical-records` & `GET /api/v1/medical-records/{id}`, (4) xử lý `403 -> 1009` vs `3102`.
- [ ] `docs/epic/CONSOLIDATED_MOBILE_COMPAT_DDL.sql` kiểm tra đầy đủ tính hợp lệ cú pháp PostgreSQL 16 với toàn bộ ràng buộc trong `sql/init.sql` (đặc biệt tháo gỡ `ck_dottonthuongda_hoancanh`, `ck_vitritonthuong_hoancanh`, bổ sung cột thiếu cho `vitritonthuong`, `nhatkyuashangngay`, `chitietdonthuoc`, và định nghĩa các bảng mới).
- [ ] Repo vẫn giữ nguyên trạng thái code sạch và toàn bộ test hiện hữu pass.

```bash
# Kiểm chứng toàn vẹn build & test không bị ảnh hưởng
.\mvnw.cmd test-compile
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng.

## 7. Điểm mở đầu cho `combo-epic`

- Dùng `wayfinder` và `grill-with-docs` tập trung chất vấn 3 quyết định kiến trúc then chốt:
  1. **Xử lý đụng độ `GET /api/v1/medical-records` & `GET /api/v1/medical-records/{id}`:** Kiểm tra toàn bộ `src/test/java/com/example/drmayday/features/medicalrecord/**` (lưu ý hiện có `PatientMedicalRecordControllerTest`, chưa có `MedicalRecordControllerTest`!) để quyết định chuyển hẳn `MedicalRecordController` sang schema chuẩn Slide (kèm `@JsonProperty` bổ sung nếu cần) hay phân nhánh theo tham số `limit` vs `size`.
  2. **Quy tắc ánh xạ `classify` sang `loai_benh_an` (`CAP` vs `MAN`) và điều kiện mở khóa `UAS7`/`Lesion`:** Trên Mobile mock hiện tại chỉ có 1 mẫu `tmpl-urticaria-v1` (*Phiếu khám Mề đay mãn tính*), nhưng câu hỏi phân loại `cq-2` có 2 lựa chọn `acute_lt_6w` (`< 6 tuần`) và `chronic_gte_6w` (`>= 6 tuần`). Cần chốt seed 2 template riêng (`tmpl-urticaria-acute-v1` → `CAP`, `tmpl-urticaria-chronic-v1` → `MAN`) hay cho phép `Lesion` gắn vào mọi `hosobenhan` thay vì chỉ `benhanmaydayman`.
  3. **Đồng bộ dữ liệu chiều ngược (nếu cần):** Liệu dữ liệu từ `answers[]` chỉ cần phục vụ luồng Mobile + Bác sĩ xem trên Mobile, hay cần map một số câu hỏi cốt lõi (như ngày khởi phát, hướng xử trí `instructions` → `phienkham.dan_do`) sang bảng cứng để báo cáo thống kê SQL hoạt động?
