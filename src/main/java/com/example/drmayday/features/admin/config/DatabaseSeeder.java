package com.example.drmayday.features.admin.config;

import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Branch;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Employee;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.entity.Role;
import com.example.drmayday.entity.Permission;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.BranchRepository;
import com.example.drmayday.repository.PersonRepository;
import com.example.drmayday.repository.EmployeeRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.RoleRepository;
import com.example.drmayday.repository.PermissionRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DatabaseSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final JdbcTemplate jdbcTemplate;
    private final BranchRepository branchRepository;
    private final RoleRepository roleRepository;
    private final PersonRepository personRepository;
    private final PatientRepository patientRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final PermissionRepository permissionRepository;
    private final PasswordEncoder passwordEncoder;

    public DatabaseSeeder(JdbcTemplate jdbcTemplate,
                          BranchRepository branchRepository,
                          RoleRepository roleRepository,
                          PersonRepository personRepository,
                          PatientRepository patientRepository,
                          EmployeeRepository employeeRepository,
                          UserAccountRepository userAccountRepository,
                          PermissionRepository permissionRepository,
                          PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.branchRepository = branchRepository;
        this.roleRepository = roleRepository;
        this.personRepository = personRepository;
        this.patientRepository = patientRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.permissionRepository = permissionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        try {
            initUserTokenVersionsTable();
            Branch defaultBranch = ensureDefaultBranch();
            ensureRoles();
            ensurePermissions();
            ensureAdminAccount(defaultBranch);
            ensureDoctorAccount(defaultBranch);
            ensurePatientAccount();
            ensureDynamicFormSeedData();
            ensureSampleClinicalData();
            log.info("DatabaseSeeder completed sample data initialization successfully.");
        } catch (Exception ex) {
            log.warn("DatabaseSeeder failed during initialization: {}", ex.getMessage());
        }
    }

    private void initUserTokenVersionsTable() {
        try {
            jdbcTemplate.execute(
                    "CREATE TABLE IF NOT EXISTS user_token_versions (" +
                    "user_id BIGINT PRIMARY KEY, " +
                    "token_version BIGINT NOT NULL DEFAULT 0, " +
                    "updated_at TIMESTAMP NOT NULL" +
                    ")"
            );
        } catch (Exception ex) {
            log.error("Unable to initialize the user_token_versions table", ex);
        }
    }

    private Branch ensureDefaultBranch() {
        return branchRepository.findFirstByOrderByBranchIdAsc().orElseGet(() -> {
            Branch branch = new Branch();
            branch.setName("Phòng khám Đa khoa DrMayDay - Cơ sở chính");
            branch.setAddress("123 Đường Giải Phóng, Hà Nội");
            branch.setPhoneNumber("02438888888");
            branch.setActive(true);
            return branchRepository.save(branch);
        });
    }

    private void ensureRoles() {
        if (!roleRepository.existsByName("admin")) {
            roleRepository.save(new Role(1L, "admin", "Quản trị viên", "Toàn quyền quản trị hệ thống", OffsetDateTime.now(), OffsetDateTime.now()));
        }
        if (!roleRepository.existsByName("bac_si")) {
            roleRepository.save(new Role(2L, "bac_si", "Bác sĩ", "Bác sĩ điều trị", OffsetDateTime.now(), OffsetDateTime.now()));
        }
        if (!roleRepository.existsByName("dieu_duong")) {
            roleRepository.save(new Role(3L, "dieu_duong", "Điều dưỡng", "Điều dưỡng viên hỗ trợ", OffsetDateTime.now(), OffsetDateTime.now()));
        }
        if (!roleRepository.existsByName("benh_nhan")) {
            roleRepository.save(new Role(4L, "benh_nhan", "Bệnh nhân", "Bệnh nhân sử dụng ứng dụng", OffsetDateTime.now(), OffsetDateTime.now()));
        }
    }

    private void ensureAdminAccount(Branch defaultBranch) {
        String adminPhone = "0900000001";
        if (!userAccountRepository.existsByUsername(adminPhone)) {
            Person nguoi = personRepository.findByPhoneNumber(adminPhone).orElseGet(() -> {
                Person n = Person.builder()
                        .fullName("Hệ thống Admin")
                        .phoneNumber(adminPhone)
                        .createdAt(OffsetDateTime.now())
                        .updatedAt(OffsetDateTime.now())
                        .build();
                return personRepository.save(n);
            });

            if (!employeeRepository.existsById(nguoi.getPersonId())) {
                Employee staff = Employee.builder()
                        .branchId(defaultBranch.getBranchId())
                        .person(nguoi)
                        .build();
                employeeRepository.save(staff);
            }

            Role adminRole = roleRepository.findByName("admin")
                    .orElseGet(() -> roleRepository.findById(1L).orElse(null));

            UserAccount taiKhoan = UserAccount.builder()
                    .person(nguoi)
                    .role(adminRole)
                    .username(adminPhone)
                    .passwordHash(passwordEncoder.encode("Admin@123"))
                    .active(true)
                    .createdAt(OffsetDateTime.now())
                    .updatedAt(OffsetDateTime.now())
                    .build();
            userAccountRepository.save(taiKhoan);
            log.info("Initialized the default admin account: {}", adminPhone);
        }
    }

    private void ensureDoctorAccount(Branch defaultBranch) {
        String doctorPhone = "0987654321";
        if (!userAccountRepository.existsByUsername(doctorPhone)) {
            OffsetDateTime now = OffsetDateTime.now();
            Person nguoi = personRepository.findByPhoneNumber(doctorPhone).orElseGet(() -> {
                Person n = Person.builder()
                        .fullName("Bác sĩ Nguyễn Văn B")
                        .phoneNumber(doctorPhone)
                        .birthDate(LocalDate.of(1985, 5, 15))
                        .gender("Nam")
                        .streetAddress("123 Đường Giải Phóng")
                        .communeWard("Phường Đồng Tâm")
                        .provinceCity("Hà Nội")
                        .createdAt(now)
                        .updatedAt(now)
                        .build();
                return personRepository.save(n);
            });

            if (!employeeRepository.existsById(nguoi.getPersonId())) {
                Employee staff = Employee.builder()
                        .branchId(defaultBranch.getBranchId())
                        .person(nguoi)
                        .build();
                employeeRepository.save(staff);
            }

            Role doctorRole = roleRepository.findByName("bac_si")
                    .orElseGet(() -> roleRepository.findById(2L).orElse(null));

            UserAccount taiKhoan = UserAccount.builder()
                    .person(nguoi)
                    .role(doctorRole)
                    .username(doctorPhone)
                    .passwordHash(passwordEncoder.encode("Doctor@123"))
                    .active(true)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            userAccountRepository.save(taiKhoan);
            log.info("Initialized the default doctor account: {}", doctorPhone);
        }
    }

    private void ensurePatientAccount() {
        String patientPhone = "0912345678";
        if (!userAccountRepository.existsByUsername(patientPhone)) {
            Person nguoi = personRepository.findByPhoneNumber(patientPhone).orElseGet(() -> {
                Person n = Person.builder()
                        .fullName("Nguyễn Văn A")
                        .phoneNumber(patientPhone)
                        .birthDate(LocalDate.of(1990, 1, 1))
                        .gender("Nam")
                        .streetAddress("123 Đường ABC, Phường 1, Quận 1, TP.HCM")
                        .createdAt(OffsetDateTime.now())
                        .updatedAt(OffsetDateTime.now())
                        .build();
                return personRepository.save(n);
            });

            if (!patientRepository.existsById(nguoi.getPersonId())) {
                Patient patient = Patient.builder()
                        .ethnicity("Kinh")
                        .occupation("Khac")
                        .healthInsuranceNumber("DN4010123456789")
                        .person(nguoi)
                        .build();
                patientRepository.save(patient);
            }

            Role patientRole = roleRepository.findByName("benh_nhan")
                    .orElseGet(() -> roleRepository.findById(4L).orElse(null));

            UserAccount taiKhoan = UserAccount.builder()
                    .person(nguoi)
                    .role(patientRole)
                    .username(patientPhone)
                    .passwordHash(passwordEncoder.encode("Patient@123"))
                    .active(true)
                    .createdAt(OffsetDateTime.now())
                    .updatedAt(OffsetDateTime.now())
                    .build();
            userAccountRepository.save(taiKhoan);
            log.info("Initialized the default patient account: {}", patientPhone);
        }
    }

    private void ensurePermissions() {
        Set<String> existingNames = permissionRepository.findAll().stream()
            .map(permission -> permission.getName())
                .collect(Collectors.toSet());

        if (!existingNames.contains("manage_users_v1")) {
            permissionRepository.save(Permission.builder()
                    .name("manage_users_v1")
                    .permissionGroup("USER_MANAGEMENT")
                    .description("Quản lý người dùng hệ thống")
                    .createdAt(OffsetDateTime.now())
                    .updatedAt(OffsetDateTime.now())
                    .build());
        }
        if (!existingNames.contains("manage_clinical")) {
            permissionRepository.save(Permission.builder()
                    .name("manage_clinical")
                    .permissionGroup("CLINICAL")
                    .description("Quản lý hồ sơ bệnh án")
                    .createdAt(OffsetDateTime.now())
                    .updatedAt(OffsetDateTime.now())
                    .build());
        }
    }

    private void ensureDynamicFormSeedData() {
        try {
            jdbcTemplate.execute("""
                    INSERT INTO public.form_templates (
                        template_id, ten_bieu_mau, mo_ta, phien_ban, loai_benh_an, dang_hoat_dong
                    ) VALUES
                        (
                            'tmpl-urticaria-v1',
                            'Phiếu khám Mề đay mãn tính',
                            'Mẫu khai báo triệu chứng và đánh giá lâm sàng 4 tầng cho bệnh nhân mề đay từ 6 tuần trở lên',
                            '1',
                            'MAN',
                            TRUE
                        ),
                        (
                            'tmpl-urticaria-acute-v1',
                            'Phiếu khám Mề đay cấp tính',
                            'Mẫu khai báo triệu chứng và sàng lọc yếu tố khởi phát cho đợt mề đay dưới 6 tuần',
                            '1',
                            'CAP',
                            TRUE
                        )
                    ON CONFLICT (template_id) DO NOTHING
                    """);

            jdbcTemplate.execute("""
                    INSERT INTO public.form_sections (
                        section_id, template_id, tieu_de, mo_ta, doi_tuong_dien, thu_tu, bat_buoc
                    ) VALUES
                        ('sec-patient-1', 'tmpl-urticaria-v1', 'Thông tin triệu chứng (Bệnh nhân)', 'Bệnh nhân tự khai báo các dấu hiệu khởi phát', 'patient', 1, TRUE),
                        ('sec-patdoc-2', 'tmpl-urticaria-v1', 'Tư liệu tổn thương (Chung)', 'Bệnh nhân hoặc bác sĩ đính kèm ảnh bổ sung', 'patdoc', 2, FALSE),
                        ('sec-doctor-3', 'tmpl-urticaria-v1', 'Đánh giá chuyên môn (Bác sĩ)', 'Chỉ bác sĩ điền sau khi thăm khám', 'doctor', 3, TRUE),
                        ('sec-acute-patient-1', 'tmpl-urticaria-acute-v1', 'Triệu chứng cấp tính & Dị nguyên (Bệnh nhân)', 'Khai báo đợt nổi mề đay dưới 6 tuần', 'patient', 1, TRUE),
                        ('sec-acute-patdoc-2', 'tmpl-urticaria-acute-v1', 'Hình ảnh tổn thương da (Chung)', 'Đính kèm ảnh vùng sẩn phù/phù mạch hiện tại', 'patdoc', 2, FALSE),
                        ('sec-acute-doctor-3', 'tmpl-urticaria-acute-v1', 'Kết luận & Hướng xử trí (Bác sĩ)', 'Đánh giá mức độ cấp tính và chỉ định điều trị', 'doctor', 3, TRUE)
                    ON CONFLICT (section_id) DO NOTHING
                    """);

            jdbcTemplate.execute("""
                    INSERT INTO public.form_questions (
                        question_id, section_id, noi_dung_cau_hoi, loai_cau_hoi,
                        cho_phep_anh, bat_buoc, thu_tu, goi_y_nhap, huong_dan_phu,
                        parent_question_id, show_if_answer, condition_rules, so_anh_toi_da
                    ) VALUES
                        ('q-onset-date', 'sec-patient-1', 'Ngày khởi phát đợt nổi mề đay', 'date', FALSE, TRUE, 1, 'YYYY-MM-DD', 'Nhập ngày theo định dạng YYYY-MM-DD', NULL, NULL, NULL, NULL),
                        ('q-itch-days', 'sec-patient-1', 'Số ngày ngứa liên tục gần đây', 'number', FALSE, TRUE, 2, 'Ví dụ: 5', 'Nhập số nguyên dương', NULL, NULL, NULL, NULL),
                        ('q-has-rash', 'sec-patient-1', 'Bạn có đang nổi mẩn đỏ / sẩn phù trên da không?', 'radio', TRUE, TRUE, 3, NULL, NULL, NULL, NULL, NULL, 2),
                        ('q-triggers', 'sec-patient-1', 'Yếu tố nghi ngờ khởi phát', 'checkbox', FALSE, FALSE, 6, NULL, NULL, NULL, NULL, NULL, NULL),
                        ('q-extra-photo', 'sec-patdoc-2', 'Ảnh vùng da cần theo dõi thêm', 'image_upload', TRUE, FALSE, 1, NULL, 'Tối đa 3 ảnh', NULL, NULL, NULL, 3),
                        ('q-doctor-diagnosis', 'sec-doctor-3', 'Kết luận phân loại lâm sàng', 'text', FALSE, TRUE, 1, 'Nhập chẩn đoán sơ bộ', NULL, NULL, NULL, NULL, NULL),
                        ('q-acute-onset-date', 'sec-acute-patient-1', 'Ngày bắt đầu xuất hiện triệu chứng đợt này', 'date', FALSE, TRUE, 1, 'YYYY-MM-DD', 'Nhập ngày theo định dạng YYYY-MM-DD', NULL, NULL, NULL, NULL),
                        ('q-acute-has-rash', 'sec-acute-patient-1', 'Hiện tại bạn có đang nổi sẩn phù hoặc sưng môi/mí mắt không?', 'radio', TRUE, TRUE, 2, NULL, NULL, NULL, NULL, NULL, 2),
                        ('q-acute-triggers', 'sec-acute-patient-1', 'Tác nhân nghi ngờ tiếp xúc trước khi khởi phát', 'checkbox', FALSE, FALSE, 4, NULL, NULL, NULL, NULL, NULL, NULL),
                        ('q-acute-extra-photo', 'sec-acute-patdoc-2', 'Ảnh bổ sung vùng da tổn thương', 'image_upload', TRUE, FALSE, 1, NULL, 'Tối đa 3 ảnh', NULL, NULL, NULL, 3),
                        ('q-acute-doctor-diagnosis', 'sec-acute-doctor-3', 'Chẩn đoán lâm sàng mề đay cấp', 'text', FALSE, TRUE, 1, 'Nhập chẩn đoán sơ bộ mề đay cấp', NULL, NULL, NULL, NULL, NULL)
                    ON CONFLICT (question_id) DO NOTHING
                    """);

            jdbcTemplate.execute("""
                    INSERT INTO public.form_questions (
                        question_id, section_id, noi_dung_cau_hoi, loai_cau_hoi,
                        cho_phep_anh, bat_buoc, thu_tu, goi_y_nhap, huong_dan_phu,
                        parent_question_id, show_if_answer, condition_rules, so_anh_toi_da
                    ) VALUES
                        ('q-rash-severity', 'sec-patient-1', 'Mức độ lan rộng của vùng sẩn phù', 'radio', FALSE, TRUE, 4, NULL, NULL, 'q-has-rash', '"yes"'::jsonb, NULL, NULL),
                        ('q-rash-note', 'sec-patient-1', 'Mô tả chi tiết các vùng sẩn phù nặng', 'text', FALSE, TRUE, 5, 'Ví dụ: Lan ra mặt, cổ và hai cánh tay', NULL, 'q-rash-severity', '"severe"'::jsonb, NULL, NULL),
                        ('q-acute-rash-note', 'sec-acute-patient-1', 'Mô tả vị trí và diễn tiến vùng sẩn phù/phù mạch', 'text', FALSE, TRUE, 3, 'Ví dụ: Sẩn phù hai cánh tay sau ăn 30 phút', NULL, 'q-acute-has-rash', '"yes"'::jsonb, NULL, NULL)
                    ON CONFLICT (question_id) DO NOTHING
                    """);

            jdbcTemplate.execute("""
                    INSERT INTO public.form_question_options (
                        option_id, question_id, gia_tri_lua_chon, nhan_hien_thi, kich_hoat_tai_anh, thu_tu
                    ) VALUES
                        ('opt-rash-yes', 'q-has-rash', 'yes', 'Có nổi mẩn', TRUE, 1),
                        ('opt-rash-no', 'q-has-rash', 'no', 'Không nổi mẩn', FALSE, 2),
                        ('opt-sev-mild', 'q-rash-severity', 'mild', 'Nhẹ (1 vùng)', FALSE, 1),
                        ('opt-sev-severe', 'q-rash-severity', 'severe', 'Nặng (nhiều vùng)', FALSE, 2),
                        ('opt-trig-food', 'q-triggers', 'food', 'Thực phẩm', FALSE, 1),
                        ('opt-trig-weather', 'q-triggers', 'weather', 'Thời tiết lạnh/nóng', FALSE, 2),
                        ('opt-trig-drug', 'q-triggers', 'drug', 'Thuốc điều trị', TRUE, 3),
                        ('opt-acute-rash-yes', 'q-acute-has-rash', 'yes', 'Có nổi sẩn phù / sưng nề', TRUE, 1),
                        ('opt-acute-rash-no', 'q-acute-has-rash', 'no', 'Hiện đã lặn', FALSE, 2),
                        ('opt-acute-trig-food', 'q-acute-triggers', 'food', 'Thực phẩm / Hải sản', FALSE, 1),
                        ('opt-acute-trig-drug', 'q-acute-triggers', 'drug', 'Thuốc mới sử dụng', TRUE, 2),
                        ('opt-acute-trig-insect', 'q-acute-triggers', 'insect', 'Côn trùng đốt', FALSE, 3)
                    ON CONFLICT (option_id) DO NOTHING
                    """);

            jdbcTemplate.execute("""
                    INSERT INTO public.classify_questions (
                        classify_question_id, noi_dung_cau_hoi, thu_tu, default_template_id, dang_hoat_dong
                    ) VALUES
                        ('cq-1', 'Triệu chứng chính bạn đang gặp phải là gì?', 1, 'tmpl-urticaria-v1', TRUE),
                        ('cq-2', 'Thời gian xuất hiện triệu chứng lần này?', 2, 'tmpl-urticaria-v1', TRUE)
                    ON CONFLICT (classify_question_id) DO NOTHING
                    """);

            jdbcTemplate.execute("""
                    INSERT INTO public.classify_question_options (
                        classify_option_id, classify_question_id, gia_tri_lua_chon,
                        nhan_hien_thi, target_template_id, thu_tu, uu_tien_phan_loai
                    ) VALUES
                        ('opt-cq-1', 'cq-1', 'urticaria_rash', 'Nổi mẩn đỏ, sẩn phù, ngứa da (Mề đay)', 'tmpl-urticaria-v1', 1, 1),
                        ('opt-cq-2', 'cq-1', 'urticaria_followup', 'Tái khám theo dõi diễn tiến mề đay', 'tmpl-urticaria-v1', 2, 1),
                        ('opt-cq-3', 'cq-2', 'acute_lt_6w', 'Dưới 6 tuần (Cấp tính)', 'tmpl-urticaria-acute-v1', 1, 10),
                        ('opt-cq-4', 'cq-2', 'chronic_gte_6w', 'Từ 6 tuần trở lên (Mãn tính)', 'tmpl-urticaria-v1', 2, 10)
                    ON CONFLICT (classify_option_id) DO NOTHING
                    """);

            log.info("Ensured idempotent dynamic form templates and classify questions seed data.");
        } catch (Exception ex) {
            log.debug("Skipped dynamic form seed initialization: {}", ex.getMessage());
        }
    }

    private void ensureSampleClinicalData() {
        try {
            Integer featureCount = jdbcTemplate.queryForObject("SELECT count(*) FROM dacdiemsanphu", Integer.class);
            if (featureCount == null || featureCount == 0) {
                jdbcTemplate.execute("INSERT INTO dacdiemsanphu (ten_dac_diem, mo_ta) VALUES " +
                        "('Hinh dang tron / bau duc', 'San phu tron hoac bau duc'), " +
                        "('Hinh dang dia ly', 'San phu da cung, vien nham nho'), " +
                        "('Mau do hong', 'San phu mau do hong')");
                log.info("Initialized the sample wheal feature catalogue.");
            }

            Integer visitCount = jdbcTemplate.queryForObject("SELECT count(*) FROM phienkham", Integer.class);
            if (visitCount == null || visitCount == 0) {
                Long patientId = jdbcTemplate.queryForObject("SELECT ma_benh_nhan FROM benhnhan LIMIT 1", Long.class);
                Long doctorId = jdbcTemplate.queryForObject("SELECT ma_nhan_vien FROM nhanvien LIMIT 1", Long.class);

                if (patientId != null && doctorId != null) {
                    Long capRecordId = jdbcTemplate.queryForObject(
                            "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai) VALUES (?, 'CAP', 'in_progress') RETURNING ma_ho_so",
                            Long.class, patientId);
                    jdbcTemplate.update("INSERT INTO benhanmaydaycap (ma_ho_so, nhap_vien) VALUES (?, false)", capRecordId);
                    Long capVisitId = jdbcTemplate.queryForObject(
                            "INSERT INTO phienkham (ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu) VALUES (?, ?, 'CAP', CURRENT_DATE, 1) RETURNING ma_phien_kham",
                            Long.class, capRecordId, doctorId);
                    jdbcTemplate.update("INSERT INTO phienkhamcap (ma_phien_kham, co_san_phu, so_lan_non) VALUES (?, true, 0)", capVisitId);

                    Long manRecordId = jdbcTemplate.queryForObject(
                            "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai) VALUES (?, 'MAN', 'in_progress') RETURNING ma_ho_so",
                            Long.class, patientId);
                    jdbcTemplate.update("INSERT INTO benhanmaydayman (ma_ho_so) VALUES (?)", manRecordId);
                    Long manVisitId = jdbcTemplate.queryForObject(
                            "INSERT INTO phienkham (ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu) VALUES (?, ?, 'MAN', CURRENT_DATE, 1) RETURNING ma_phien_kham",
                            Long.class, manRecordId, doctorId);
                    jdbcTemplate.update("INSERT INTO phienkhamman (ma_phien_kham, hien_tai_co_san_phu) VALUES (?, true)", manVisitId);

                    log.info("Initialized sample records and visits: CAP exam_id={}, MAN exam_id={}", capVisitId, manVisitId);
                }
            }
        } catch (Exception ex) {
            log.debug("Skipped sample clinical data initialization: {}", ex.getMessage());
        }
    }
}
