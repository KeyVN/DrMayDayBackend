# DrMayDay Backend & Mobile

Hệ thống quản lý khám chữa bệnh và theo dõi bệnh mề đay/da liễu từ xa, kết nối ứng dụng di động `DrMayDayMobile` (theo hợp đồng Slide APIs) với nền tảng cơ sở dữ liệu lâm sàng chuyên khoa `DrMayDayBackend`.

## Language

### Vai trò & Định danh

**Patient**:
Người bệnh khai báo triệu chứng, chụp ảnh theo dõi tổn thương da, chấm điểm UAS7 hằng ngày và tra cứu đơn thuốc hoặc kết quả xét nghiệm; định danh nghiệp vụ thống nhất theo mã người bệnh (`benhnhan` / `nguoi`).
_Avoid_: User, client, customer, benh_nhan (trong hợp đồng API và tầng domain)

**Doctor**:
Bác sĩ hoặc nhân viên y tế tìm kiếm bệnh nhân, tiếp nhận hồ sơ chờ khám, điền đánh giá chuyên môn, chỉ định xét nghiệm, kê đơn thuốc và đóng ca khám (`nhanvien` / `nguoi`, xác thực phiên làm việc qua `taikhoan`).
_Avoid_: Staff, physician, bac_si, nhan_vien (trong hợp đồng API Mobile)

### Hồ sơ bệnh án & Cầu nối Lâm sàng

**Medical Record**:
Một hồ sơ bệnh án gắn với một `Patient`, một `Template` (trên luồng biểu mẫu động), một phân loại lâm sàng cấp/mạn và một `Doctor` phụ trách khi đã được tiếp nhận (`hosobenhan`).
_Avoid_: Ticket, case file, form submission, ho_so_benh_an

**Active Medical Record**:
Một `Medical Record` của `Patient` đang ở trạng thái chưa kết thúc (`draft`, `pending`, hoặc `in_progress`), là điều kiện tiên quyết để ghi nhận dữ liệu theo dõi dọc và ngăn tạo trùng hồ sơ mới khi chưa đóng ca cũ.
_Avoid_: Open ticket, current form, ho_so_dang_mo

**Acute Urticaria Record**:
Bản ghi chuyên khoa mề đay cấp tính (thời gian diễn tiến dưới 6 tuần, mã loại `CAP`) gắn một-một với `Medical Record` tương ứng (`benhanmaydaycap`).
_Avoid_: Short-term record, cap_record, benh_an_cap

**Chronic Urticaria Record**:
Bản ghi chuyên khoa mề đay mạn tính (thời gian diễn tiến từ 6 tuần trở lên, mã loại `MAN`) gắn một-một với `Medical Record` tương ứng (`benhanmaydayman`), đủ tư cách mở khóa theo dõi `UAS7`.
_Avoid_: Long-term record, man_record, benh_an_man

**Medical Visit**:
Một phiên thăm khám lâm sàng cụ thể của `Doctor` thuộc một `Medical Record`, đi kèm bản ghi triệu chứng chuyên biệt cấp hoặc mạn (`phienkham` cùng `phienkhamcap` hoặc `phienkhamman`).
_Avoid_: Appointment, encounter, buoi_kham (dùng `Exam` riêng cho nhóm endpoint chuyên khoa `/api/v1/exams`)

### Biểu mẫu động & Media

**Classification Question**:
Câu hỏi sàng lọc ban đầu giúp xác định `Template` và phân nhóm cấp/mạn phù hợp trước khi `Patient` khởi tạo `Medical Record`.
_Avoid_: Triage survey, pre-question, cau_hoi_phan_loai

**Template**:
Mẫu phiếu khám động 4 tầng (`Template → Template Section → Template Question → Template Option`) định nghĩa cấu trúc khai báo triệu chứng, phân quyền người điền và quy tắc rẽ nhánh câu hỏi con.
_Avoid_: Form config, schema, survey, bieu_mau

**Template Section**:
Một phân đoạn bước (step) trong `Template`, quy định vai trò được phép điền (`patient`, `doctor`, hoặc `patdoc`) và thứ tự hiển thị.
_Avoid_: Form page, group, phan_bieu_mau

**Template Question**:
Một câu hỏi đơn lẻ thuộc `Template Section`, mang kiểu nhập liệu xác định (`text`, `number`, `date`, `radio`, `checkbox`, `image_upload`) và điều kiện hiển thị phụ thuộc câu hỏi cha.
_Avoid_: Field, input item, cau_hoi

**Template Option**:
Một lựa chọn trả lời định sẵn của `Template Question` kiểu chọn một hoặc chọn nhiều, có thể kích hoạt yêu cầu đính kèm ảnh minh chứng.
_Avoid_: Choice, enum item, lua_chon

**Record Answer**:
Câu trả lời đã lưu của `Patient` hoặc `Doctor` cho một `Template Question` cụ thể bên trong một `Medical Record`.
_Avoid_: Submission value, field response, cau_tra_loi

**Media Attachment**:
Tệp hình ảnh y tế được tải lên kho lưu trữ tập trung kèm đường dẫn truy cập để liên kết vào câu trả lời biểu mẫu hoặc ảnh tổn thương da (`tepdinhkem`).
_Avoid_: Raw blob, local file, tep_dinh_kem (trong hợp đồng API Slide)

**Answer Image Link**:
Liên kết giữa một `Media Attachment` với một `Template Question` (và tùy chọn đáp án kích hoạt) của người dùng trước hoặc sau khi `Medical Record` được khởi tạo; gỡ liên kết này không xóa `Media Attachment` gốc.
_Avoid_: Question attachment, inline blob, anh_cau_tra_loi

### Thang điểm UAS7 & Theo dõi Tổn thương da

**UAS7**:
Thang điểm đánh giá mức độ hoạt động của bệnh mề đay mạn tính theo chu kỳ 7 ngày (tổng điểm tuần từ 0 đến 42), cộng gộp từ nhật ký hằng ngày gồm `HSS7` và `ISS7` (`nhatkyuashangngay`).
_Avoid_: Daily allergy score, itch index, diem_hang_ngay

**HSS7**:
Điểm mức độ sẩn phù/ngứa thành phần thứ nhất trong ngày (thang 0 đến 3) thuộc thang `UAS7`.
_Avoid_: Wheal rating, hives level

**ISS7**:
Điểm mức độ ngứa/sẩn phù thành phần thứ hai trong ngày (thang 0 đến 3) thuộc thang `UAS7`.
_Avoid_: Itch rating, pruritus level

**UAS7 Tracking Cycle**:
Chu kỳ theo dõi 7 ngày liên tiếp của `Patient` dùng để gom nhóm và tổng hợp nhật ký `UAS7` trên hồ sơ chuyên khoa (`chukytheodoiuas7`).
_Avoid_: Scoring week, uas_period

**Lesion Episode**:
Một đợt bùng phát tổn thương da của `Patient` gắn với một `Medical Record`, ghi nhận thời điểm khởi phát, nhãn bối cảnh (`context_tags`) và tiền sử dùng thuốc gần thời điểm xuất hiện (`dottonthuongda`).
_Avoid_: Flare-up, skin incident, dot_bung_phat

**Lesion Location**:
Một vùng giải phẫu cụ thể trên cơ thể xuất hiện tổn thương thuộc một `Lesion Episode` (`vitritonthuong`).
_Avoid_: Body spot, skin area, vi_tri_da

**Lesion Photo**:
Bản ghi ảnh chụp tiến triển tổn thương tại một `Lesion Location`, gắn với một `Media Attachment`, một `Lesion Milestone`, điểm triệu chứng NRS (ngứa, đau, bỏng rát từ 0–10) và kết quả đếm sẩn phù nếu có (`anhchuptonthuong`).
_Avoid_: Progress image, spot photo, anh_ton_thuong

**Lesion Milestone**:
Mốc giai đoạn tiến triển của một `Lesion Photo`, nhận một trong ba giá trị chuẩn: `start` (khởi phát), `peak` (đỉnh điểm), hoặc `normal` (hồi phục).
_Avoid_: Photo stage, lesion phase, moc_anh

**AI Predict Service**:
Dịch vụ suy luận thị giác máy tính độc lập bên ngoài `DrMayDayBackend`, nhận ảnh tổn thương da để ước tính số lượng nốt sẩn phù và chỉ số AUAS cục bộ.
_Avoid_: Backend AI, internal ML module

### Cận lâm sàng, Điều trị & Thông báo

**Lab Request**:
Phiếu chỉ định xét nghiệm tự do do `Doctor` phụ trách lập cho một `Medical Record`, gồm danh sách hạng mục xét nghiệm (`Lab Request Item`) và kết quả trả về tương ứng trên luồng di động (`lab_requests`, `lab_request_items`).
_Avoid_: Test order, lab ticket (phân biệt rõ với `Clinical Test Result`)

**Clinical Test Result**:
Bảng kết quả cận lâm sàng định lượng/định tính cố định theo chỉ số chuyên khoa mề đay cấp hoặc mạn gắn với `Medical Visit` (`ketquacanlamsang`, `ketquacanlamsangcap`, `ketquacanlamsangman`).
_Avoid_: Lab request, free-text lab

**Prescription**:
Đơn thuốc điện tử do `Doctor` lập cho một `Medical Record` (thông qua `Medical Visit` tương ứng), gồm ghi chú điều trị và danh sách thuốc chi tiết về liều dùng, tần suất, thời gian dùng và hướng dẫn sử dụng (`donthuoc`, `chitietdonthuoc`).
_Avoid_: Drug order, medication list, toa_thuoc

**Device Token**:
Mã định danh thiết bị nhận thông báo đẩy (FCM) gắn với tài khoản người dùng và nền tảng hệ điều hành (`android` hoặc `ios`).
_Avoid_: Push key, phone token

**Notification**:
Thông báo nghiệp vụ gửi tới hộp thư trong ứng dụng và/hoặc kênh đẩy của người dùng, phân loại theo `appointment`, `lab_result`, hoặc `general` kèm mã tham chiếu điều hướng sâu (`reference_id`).
_Avoid_: Alert, system message, inbox mail
