---
id: "08"
title: "Điều chỉnh Tầng 1 /api/v1/lesions và xây mới Tầng 2–3 lesion-locations, lesion-photos"
type: task-brief
wave: 4
size: M
status: pending
primary_skill: combo-feature
supporting_skill: none
suggested_branch: feat/lesion-three-tier-api
blocked_by:
  - ./02-media-image-attachments-compat.md
  - ./04-template-dynamic-form-and-ddl.md
  - ./06-medical-record-and-doctor-case-bridge.md
blocks: []
files_owned:
  - src/main/java/com/example/drmayday/entity/SkinLesionEpisode.java
  - src/main/java/com/example/drmayday/entity/LesionLocation.java
  - src/main/java/com/example/drmayday/entity/LesionPhoto.java
  - src/main/java/com/example/drmayday/repository/SkinLesionEpisodeRepository.java
  - src/main/java/com/example/drmayday/repository/LesionLocationRepository.java
  - src/main/java/com/example/drmayday/repository/LesionPhotoRepository.java
  - src/main/java/com/example/drmayday/features/lesion/controller/SlideLesionController.java
  - src/main/java/com/example/drmayday/features/lesion/controller/LesionLocationController.java
  - src/main/java/com/example/drmayday/features/lesion/controller/LesionPhotoController.java
  - src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionEpisodeRequest.java
  - src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionEpisodeResponse.java
  - src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionPageResponse.java
  - src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionLocationRequest.java
  - src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionLocationResponse.java
  - src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionPhotoRequest.java
  - src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionPhotoResponse.java
  - src/main/java/com/example/drmayday/features/lesion/service/SlideLesionTrackingService.java
  - src/main/java/com/example/drmayday/features/lesion/service/impl/SlideLesionTrackingServiceImpl.java
  - src/test/java/com/example/drmayday/features/lesion/controller/SlideLesionTrackingControllerTest.java
  - src/test/java/com/example/drmayday/features/lesion/service/SlideLesionTrackingServiceImplTest.java
files_additive_hub: []
files_readonly:
  - GLOSSARY.md
  - docs/adr/0001-hybrid-dynamic-record-bridge.md
  - docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md
  - docs/epic/HANDOFF.md
  - sql/init.sql
  - src/main/java/com/example/drmayday/common/dto/BaseResponse.java
  - src/main/java/com/example/drmayday/common/exception/ErrorCode.java
  - src/main/java/com/example/drmayday/common/security/SecurityUtils.java
  - src/main/java/com/example/drmayday/entity/MedicalRecord.java
  - src/main/java/com/example/drmayday/entity/Attachment.java
  - src/main/java/com/example/drmayday/repository/MedicalRecordRepository.java
  - src/main/java/com/example/drmayday/repository/AttachmentRepository.java
  - src/main/java/com/example/drmayday/features/media/service/StorageService.java
  - src/main/java/com/example/drmayday/features/lesion/controller/LesionEpisodeController.java
  - src/main/java/com/example/drmayday/features/lesion/service/impl/LesionEpisodeServiceImpl.java
  - src/test/java/com/example/drmayday/features/lesion/controller/LesionEpisodeControllerTest.java
  - src/test/java/com/example/drmayday/features/lesion/service/LesionEpisodeServiceImplTest.java
---

# 08: Điều chỉnh Tầng 1 /api/v1/lesions và xây mới Tầng 2–3 lesion-locations, lesion-photos

> **Chỉ thị kích hoạt Agent (Bắt buộc):**
> 1. Kích hoạt và chạy trọn vẹn `combo-feature`; dừng tại mọi Checkpoint của combo.
> 2. **Nhánh & Worktree:** **Wave 4 chạy song song với [./09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) và [./10-lab-request-module.md](./10-lab-request-module.md) — trước khi sửa code, bắt buộc kích hoạt `using-git-worktrees` (ưu tiên native worktree tool nếu harness hỗ trợ) để làm việc trên nhánh `feat/lesion-three-tier-api` tách từ `main`** *(chỉ chạy sau khi [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) đã merge vào `main`)*.
> 3. **Ràng buộc phạm vi:** Chỉ tạo/sửa đúng các file nguồn và file test đã liệt kê trong `files_owned`. Nếu phát sinh cần sửa file ngoài danh sách, dừng báo người dùng kiểm tra overlap với các task cùng Wave.
> 4. Khi hoàn tất, nhắc người dùng đánh dấu `[x]` cho mục `08` trong [00-INDEX.md](./00-INDEX.md) **trên `main` sau khi merge** và dọn worktree nếu đã mở (không sửa `00-INDEX.md` hay YAML `status` trong nhánh thực thi; YAML `status` sẽ được đồng bộ khi Resume Dispatch).

## 1. Mục tiêu & Yêu cầu gốc

- **Giá trị đầu ra:** Triển khai trọn bộ API theo dõi tổn thương da 3 tầng chuẩn Slide 9 (`Lesion Episode → Lesion Location → Lesion Photo`: `/api/v1/lesions*`, `/api/v1/lesion-locations*`, `/api/v1/lesion-photos*`), hỗ trợ cả bệnh án `'CAP'` lẫn `'MAN'`, giải tham chiếu tự động bí danh cứng `"mr-active-001"` từ thanh điều hướng Mobile, và trả kèm `attachment: { id, file_url }` + `annotated_url` để tắt cờ `USE_MOCK.lesion = false` mà vẫn bảo toàn 100% `/api/v1/lesion-episodes*` hiện hữu.
- **Yêu cầu gốc từ backlog:** Mở rộng Tầng 1 `/api/v1/lesions` và xây mới Tầng 2–3 `/api/v1/lesion-locations*`, `/api/v1/lesion-photos*` theo chuẩn `lesion.contract.ts` và `lesionRepository.ts` của `DrMayDayMobile`.

## 2. Hiện trạng & Hành vi mục tiêu

- **Hiện trạng (As-Is):**
  - Backend mới chỉ có Tầng 1 cũ tại `LesionEpisodeController` (`/api/v1/lesion-episodes`) nhận/trả khóa tiếng Việt (`ten_dot_ton_thuong_da`, `ho_so_man_id`, `hoan_canh_xuat_hien`), ép hồ sơ phải là loại `'MAN'` và trả mảng phẳng không phân trang; chưa có API cho `LesionLocation` và `LesionPhoto`.
  - 3 Entity `SkinLesionEpisode`, `LesionLocation`, `LesionPhoto` chưa ánh xạ các cột mới đã được gói DDL tổng mở ở Wave 2 (`dottonthuongda.ma_ho_so`, `vitritonthuong.mo_ta`, `anhchuptonthuong.url_anh_phan_tich`).
- **Mục tiêu (To-Be):**
  1. **Mở rộng 3 Entity & 3 Repository (giữ tương thích ngược cho `LesionEpisodeServiceImpl`):**
     - `SkinLesionEpisode`: thêm `@Column(name = "ma_ho_so") private Long medicalRecordId;` và gỡ `length = 255` trên `hoan_canh_xuat_hien` (`TEXT`).
     - `LesionLocation`: thêm `@Column(name = "mo_ta") private String description;` và gỡ `length = 255` trên `hoan_canh_xuat_hien` (`TEXT`).
     - `LesionPhoto`: thêm `@Column(name = "url_anh_phan_tich", length = 500) private String annotatedUrl;`.
  2. **Tầng 1 — `SlideLesionController` (`/api/v1/lesions` — `lesion01..06`):**
     - `GET /api/v1/lesions`: nhận `medical_record_id?`, `page` (mặc định `1`), `limit` (mặc định `20`) → trả phân trang `{ items, page, limit, total_records, total_pages }` của `SlideLesionEpisodeResponse`. Lưu ý khớp cả bản ghi gắn qua `ma_ho_so` lẫn bản ghi cũ gắn qua `ma_ho_so_man` (và xuất `medical_record_id = COALESCE(ma_ho_so, ma_ho_so_man)`).
     - `POST /api/v1/lesions`, `GET /api/v1/lesions/{id}`, `PUT /api/v1/lesions/{id}`, `DELETE /api/v1/lesions/{id}`: khi tạo cho hồ sơ loại `'MAN'`, điền đồng thời cả `ma_ho_so = recordId` và `ma_ho_so_man = recordId`; khi tạo cho hồ sơ loại `'CAP'`, điền `ma_ho_so = recordId` và `ma_ho_so_man = null`. Khi xóa đợt còn `LesionLocation` hoặc `LesionPhoto` con → ném `"1010"` (`409`) hoặc xóa cascade theo thiết kế thống nhất (kiểm tra constraint `ON DELETE RESTRICT` trong `sql/init.sql`: `fk_vitri_dottonthuong` và `fk_anh_vitri` đều là `ON DELETE RESTRICT`, nên xóa tuần tự con hoặc chặn `"1010"` — xem mục Edge cases bên dưới).
  3. **Tầng 2 — `LesionLocationController` (`/api/v1/lesion-locations` — `loc01..05`):**
     - `GET /api/v1/lesion-locations/episode/{episode_id}`, `POST /api/v1/lesion-locations`, `PUT /api/v1/lesion-locations/{id}`, `DELETE /api/v1/lesion-locations/{id}` (ánh xạ `episode_id` ↔ `ma_dot_ton_thuong_da`, `body_part` ↔ `vi_tri_co_the`, `context_tags` ↔ `hoan_canh_xuat_hien`, `context_other` ↔ `hoan_canh_xuat_hien_khac`, `medication_name` ↔ `ten_thuoc_lien_quan`, `medication_taken_ago` ↔ `thoi_gian_dung_thuoc_truoc_khi_xuat_hien`, `medication_unit` `'hour'|'day'` ↔ `don_vi_thoi_gian`, `description` ↔ `mo_ta`).
  4. **Tầng 3 — `LesionPhotoController` (`/api/v1/lesion-photos` — `lphoto01..04`):**
     - `GET /api/v1/lesion-photos/location/{location_id}` (`lphoto02` theo ADR-0002), `POST /api/v1/lesion-photos`, `PUT /api/v1/lesion-photos/{id}`, `DELETE /api/v1/lesion-photos/{id}`.
     - Ánh xạ `location_id` ↔ `ma_vi_tri_ton_thuong` (đồng thời điền `ma_dot_ton_thuong_da` từ `location.skinLesionEpisodeId`), `attachment_id` ↔ `ma_tep_dinh_kem`, `milestone` (`'start'|'peak'|'normal'`) ↔ `moc_tien_trien`, `taken_at` ↔ `thoi_diem_chup`, `itch_score`/`pain_score`/`burn_score` (`0..10`) ↔ `diem_ngua_nrs`/`diem_dau_nrs`/`diem_bong_rat_nrs`, `hives_count` ↔ `so_luong_not_san`, `local_auas` ↔ `chi_so_auas_cuc_bo`, `annotated_url` ↔ `url_anh_phan_tich`. Khi tạo ảnh mà `attachment.medicalRecordId == null`, tự gắn luôn `attachment.medicalRecordId = episodeRecordId`.
- **Điểm khóa Schema & Bẫy thực thi bắt buộc tuân thủ (từ `HANDOFF.md` & `lesionRepository.ts`):**
  - **Bẫy chuỗi cứng `"mr-active-001"`:** Khi người dùng mở màn Tổn thương da trực tiếp từ thanh tab dưới cùng (`PatientTabs` → `LesionEpisodeListScreen` / `LesionEpisodeFormScreen`), Mobile gửi cứng `medical_record_id = "mr-active-001"`. Backend **bắt buộc** giải tham chiếu `"mr-active-001"` (hoặc `medical_record_id` rỗng đối với `PATIENT`) sang hồ sơ active hiện tại (`CAP` hoặc `MAN`, `status NOT IN ('completed', 'cancelled')`) của bệnh nhân qua `MedicalRecordRepository#findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc`:
    - Nếu bệnh nhân chưa có hồ sơ active nào → bắt buộc ném `SLIDE_NOT_FOUND` (`"9994"`, HTTP `404` — khớp hàm `isNoActiveMedicalRecordError` dòng 142 của `lesionRepository.ts`).
    - Nếu ghi/sửa/xóa ở bất kỳ tầng nào (Tầng 1, 2, 3) trên hồ sơ đã `completed` hoặc `cancelled` → bắt buộc ném `SLIDE_CONFLICT` (`"1010"`, HTTP `409` — khớp `isCompletedMedicalRecordError` dòng 146 của `lesionRepository.ts`).
  - **Bẫy định dạng `context_tags` hai chiều:** Khi gửi lên (`createLesionEpisode`, `updateLesionEpisode`, `createLesionLocation`, `updateLesionLocation`), `lesionRepository.ts` gọi `serializeContextTags(...)` biến mảng thành **chuỗi JSON** (ví dụ `'["after_food","stress"]'`), nhưng client khác hoặc test có thể gửi trực tiếp mảng JSON `["after_food","stress"]`. DTO Request cần nhận linh hoạt cả `String` lẫn `List<String>` (ví dụ qua `JsonNode` / custom deserializer), lưu chuỗi JSON vào `hoan_canh_xuat_hien`, và trả ra `List<String>` (hoặc mảng rỗng `[]` khi `null`).
  - **Khóa route `lphoto02` & nhúng `attachment`:** Route danh sách ảnh bắt buộc mở tại `GET /api/v1/lesion-photos/location/{location_id}` (cũng được `doctorCaseDetailRepository.ts#getCaseLesionPhotos` gọi khi Bác sĩ xem ảnh ca bệnh!) và mỗi phần tử `SlideLesionPhotoResponse` phải kèm `attachment: { id, file_url }` (dựng qua `StorageService#resolvePublicUrl`) cùng `annotated_url`.
  - **Edge cases & Xử lý xóa phân cấp:**
    - `DELETE /api/v1/lesions/{id}` và `DELETE /api/v1/lesion-locations/{id}`: kiểm tra trên `lesionMock.ts` Mobile cho phép xóa đợt/vị trí từ màn quản lý của bệnh nhân, nhưng FK trong `sql/init.sql` (`fk_vitri_dottonthuong`, `fk_anh_vitri`) là `ON DELETE RESTRICT` → khi xóa `LesionLocation` hãy xóa các `LesionPhoto` con thuộc vị trí đó trước (giữ nguyên `tepdinhkem`), và khi xóa `SkinLesionEpisode` trên `/api/v1/lesions/{id}` hãy xóa các `LesionPhoto` + `LesionLocation` con thuộc đợt đó trong cùng `@Transactional` (lưu ý **không** áp dụng xóa dây chuyền này vào `/api/v1/lesion-episodes/{id}` cũ vì test cũ đang assert mã `"7009"` `EPISODE_HAS_CHILD_DATA`!).
    - Phân quyền: `PATIENT` chỉ đọc/ghi dữ liệu tổn thương thuộc hồ sơ của chính `SecurityUtils.getCurrentPersonId()` (truy cập của người khác → `"1009"` `403`); `DOCTOR`/`ADMIN` được phép đọc cả 3 tầng để hiển thị trên `DoctorCaseDetail`.

## 3. Bản đồ Mã nguồn & Giao diện Kỹ thuật

| Đường dẫn | Vai trò / Symbol chính | Quyền thao tác | Ghi chú |
| :--- | :--- | :--- | :--- |
| `src/main/java/com/example/drmayday/entity/SkinLesionEpisode.java` | `SkinLesionEpisode` | Sửa | Thêm `medicalRecordId` (`ma_ho_so`), bỏ `length = 255` trên `onsetContext` |
| `src/main/java/com/example/drmayday/entity/LesionLocation.java` | `LesionLocation` | Sửa | Thêm `description` (`mo_ta`), bỏ `length = 255` trên `onsetContext` |
| `src/main/java/com/example/drmayday/entity/LesionPhoto.java` | `LesionPhoto` | Sửa | Thêm `annotatedUrl` (`url_anh_phan_tich`) |
| `src/main/java/com/example/drmayday/repository/SkinLesionEpisodeRepository.java` | `SkinLesionEpisodeRepository` | Sửa | Thêm query `Page<SkinLesionEpisode>` lọc theo `(e.medicalRecordId = :recordId OR e.chronicMedicalRecordId = :recordId)` |
| `src/main/java/com/example/drmayday/repository/LesionLocationRepository.java` | `LesionLocationRepository` | Sửa | Thêm `findBySkinLesionEpisodeIdOrderByCreatedAtAscLesionLocationIdAsc`, `deleteBySkinLesionEpisodeId` |
| `src/main/java/com/example/drmayday/repository/LesionPhotoRepository.java` | `LesionPhotoRepository` | Sửa | Thêm `findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc`, `deleteByLesionLocationId`, `deleteBySkinLesionEpisodeId` |
| `src/main/java/com/example/drmayday/features/lesion/controller/SlideLesionController.java` | `SlideLesionController`, `LesionLocationController`, `LesionPhotoController` | Tạo mới | Mở `/api/v1/lesions*`, `/api/v1/lesion-locations*`, `/api/v1/lesion-photos*` |
| `src/main/java/com/example/drmayday/features/lesion/dto/SlideLesionEpisodeResponse.java` | Bộ DTO `SlideLesion*` | Tạo mới | Khớp `lesionEpisodeSchema`, `lesionLocationSchema`, `lesionPhotoSchema` của Mobile |
| `src/main/java/com/example/drmayday/features/lesion/service/SlideLesionTrackingService.java` | `SlideLesionTrackingService`, `SlideLesionTrackingServiceImpl` | Tạo mới | Tách riêng service Slide 3 tầng để không chạm một dòng nào vào `LesionEpisodeServiceImpl` cũ |
| `src/test/java/com/example/drmayday/features/lesion/controller/SlideLesionTrackingControllerTest.java` | `SlideLesionTrackingControllerTest`, `SlideLesionTrackingServiceImplTest` | Test (tạo mới) | Kiểm thử đầy đủ 3 tầng, giải tham chiếu `"mr-active-001"`, hồ sơ `CAP` & `MAN`, `context_tags` chuỗi JSON/mảng, mã lỗi `9994`/`1010`/`1009` |
| `src/main/java/com/example/drmayday/features/lesion/controller/LesionEpisodeController.java` | `LesionEpisodeController`, `LesionEpisodeServiceImpl` | Chỉ đọc | Giữ nguyên 100% hành vi và test cũ của `/api/v1/lesion-episodes*` |

- **State / Type / API / Event contract:**
  - Tầng 1: `GET/POST /api/v1/lesions`, `GET/PUT/DELETE /api/v1/lesions/{id}`.
  - Tầng 2: `GET /api/v1/lesion-locations/episode/{episode_id}`, `POST /api/v1/lesion-locations`, `PUT/DELETE /api/v1/lesion-locations/{id}`.
  - Tầng 3: `GET /api/v1/lesion-photos/location/{location_id}`, `POST /api/v1/lesion-photos`, `PUT/DELETE /api/v1/lesion-photos/{id}`.
- **Tài liệu nền cần tuân thủ:** `GLOSSARY.md`, `docs/adr/0001-hybrid-dynamic-record-bridge.md`, `docs/epic/DYNAMIC_RECORD_BRIDGE_SPEC.md` (mục 4.4), `docs/epic/HANDOFF.md`, `../DrMayDayMobile/src/contracts/lesion.contract.ts`, `../DrMayDayMobile/src/features/lesion/api/lesionRepository.ts`.
- **Độ tươi ngữ cảnh**: Khảo sát ngày `2026-12-01`; đối chiếu `git diff` sau khi [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) merge vào `main` trước khi sửa.

## 4. Phụ thuộc & Giao tiếp giữa các Task

- **Nhận từ `blocked_by`:**
  - [./02-media-image-attachments-compat.md](./02-media-image-attachments-compat.md) *(đã merge)* — `StorageService#resolvePublicUrl` và `Attachment` cho `LesionPhoto.attachment`.
  - [./04-template-dynamic-form-and-ddl.md](./04-template-dynamic-form-and-ddl.md) — Đã gỡ constraint `'Khac'`, chuyển `hoan_canh_xuat_hien` sang `TEXT`, thêm `dottonthuongda.ma_ho_so`, `vitritonthuong.mo_ta`, `anhchuptonthuong.url_anh_phan_tich` trong `sql/init.sql`.
  - [./06-medical-record-and-doctor-case-bridge.md](./06-medical-record-and-doctor-case-bridge.md) — Cung cấp `MedicalRecordRepository#findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc` để giải tham chiếu `"mr-active-001"`.
- **Bàn giao cho `blocks`:** Không có.
- **Lưu ý chồng lấn (Overlap):** Chạy song song hoàn toàn rời nhau với [./09-prescription-slide-adapter.md](./09-prescription-slide-adapter.md) và [./10-lab-request-module.md](./10-lab-request-module.md) ở Wave 4; không chạm `MedicalRecordRepository.java`, `AttachmentServiceImpl.java` hay `sql/init.sql`.

## 5. Phạm vi Loại trừ (Out of Scope)

- Không triển khai dịch vụ AI Predict (`POST :8000/predict` — chạy container độc lập ngoài Spring Boot; Backend chỉ lưu và trả `hives_count`, `local_auas`, `annotated_url` do Mobile gửi vào `/api/v1/lesion-photos`).
- Không sửa `LesionEpisodeController.java` hay `LesionEpisodeServiceImpl.java`.
- Không chạm vào code `DrMayDayMobile`.

## 6. Tiêu chí Nghiệm thu & Kiểm chứng

- [ ] `/api/v1/lesions` giải tham chiếu chính xác `medical_record_id = "mr-active-001"` (hoặc rỗng với `PATIENT`) sang hồ sơ active hiện tại (`CAP` hoặc `MAN`, điền thêm `ma_ho_so_man` khi là `MAN`); trả `"9994"` (`404`) khi chưa có hồ sơ active và `"1010"` (`409`) khi ghi/sửa/xóa trên hồ sơ đã kết thúc.
- [ ] Nhận và trả đúng `context_tags` (cả chuỗi JSON lẫn mảng chuỗi) cùng `context_other`, `medication_taken_ago` (kiểu số nguyên/chuỗi số tương thích `zodOptionalStringNumber`), `medication_unit` (`hour`/`day`), `description` trên cả Tầng 1 và Tầng 2.
- [ ] Mở đúng `GET /api/v1/lesion-photos/location/{location_id}` kèm `attachment: { id, file_url }`, `annotated_url`, `milestone` (`start`/`peak`/`normal`) và điểm NRS `0..10`; toàn bộ `LesionEpisodeControllerTest` & `LesionEpisodeServiceImplTest` cũ vẫn pass 100%.

```bash
# Test targeted vùng liên quan
.\mvnw.cmd test -Dtest=SlideLesionTrackingControllerTest,SlideLesionTrackingServiceImplTest,LesionEpisodeControllerTest,LesionEpisodeServiceImplTest

# Full verification của repo
.\mvnw.cmd test
```

- **Kiểm tra trình duyệt / thủ công (nếu chạm UI):** Không áp dụng (sau khi merge lên `main`, tắt cờ `USE_MOCK.lesion = false` trên Mobile).

## 7. Điểm mở đầu cho `combo-feature`

- Việc tách `SlideLesionTrackingService` độc lập với `LesionEpisodeServiceImpl` giúp bảo toàn tuyệt đối toàn bộ test cũ của `/api/v1/lesion-episodes`; chỉ cần đảm bảo khi thêm field vào 3 `@Builder` Entity (`SkinLesionEpisode`, `LesionLocation`, `LesionPhoto`) không làm thay đổi mặc định của các field cũ.
- 2 điểm cần chốt nhanh ở pha `grilling`:
  1. Kiểm tra cột `anhchuptonthuong.url_anh` trong `sql/init.sql` (`NOT NULL` hay nullable): lưu ý `LesionPhoto.imageUrl` (`url_anh`) có thể tự điền từ `resolvedFileUrl` của `Attachment` lúc tạo `LesionPhoto`, còn `annotated_url` từ AI Predict lưu riêng vào `url_anh_phan_tich` (`annotatedUrl`).
  2. Khi `DOCTOR` gọi `GET /api/v1/lesions?medical_record_id=<id>` từ `DoctorCaseDetail` (`getCaseLesionPhotos`), đảm bảo phân quyền cho phép `DOCTOR`/`BAC_SI`/`ADMIN` đọc đầy đủ cả 3 tầng.
