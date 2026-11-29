package com.example.drmayday.features.lesion;

import com.example.drmayday.features.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lesion location APIs through the real security filter chain against PostgreSQL. Every test creates
 * its own accounts and rolls back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LesionLocationApiIntegrationTest {

    private static final String BASE = "/api/v1/lesion-locations";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ObjectMapper objectMapper;

    private long ownerId;
    private String owner;
    private String otherPatient;
    private String doctor;
    private String admin;
    private String nurse;
    private long episodeId;

    @BeforeEach
    void setUp() {
        ownerId = givenPatient();
        owner = tokenFor(givenAccount(ownerId, "benh_nhan"), "benh_nhan");
        otherPatient = tokenFor(givenAccount(givenPatient(), "benh_nhan"), "benh_nhan");
        doctor = tokenFor(givenAccount(givenPerson(), "bac_si"), "bac_si");
        admin = tokenFor(givenAccount(givenPerson(), "admin"), "admin");
        nurse = tokenFor(givenAccount(givenPerson(), "dieu_duong"), "dieu_duong");
        episodeId = givenEpisode(ownerId);
    }

    private long givenEpisode(long patientId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO dottonthuongda (ma_benh_nhan, ten_dot_ton_thuong_da) VALUES (?, 'Dot test') "
                        + "RETURNING ma_dot_ton_thuong_da", Long.class, patientId);
    }

    private <T> T column(String column, long locationId, Class<T> type) {
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM vitritonthuong WHERE ma_vi_tri_ton_thuong = ?", type, locationId);
    }

    private long givenPerson() {
        return jdbcTemplate.queryForObject(
                "INSERT INTO nguoi (ho_ten, so_dien_thoai) VALUES ('Nguoi test', '0988000000') RETURNING ma_nguoi",
                Long.class);
    }

    private long givenPatient() {
        long personId = givenPerson();
        jdbcTemplate.update("INSERT INTO benhnhan (ma_benh_nhan) VALUES (?)", personId);
        return personId;
    }

    private long givenAccount(long personId, String role) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO taikhoan (ma_nguoi, ma_vai_tro, ten_dang_nhap, mat_khau_ma_hoa) "
                        + "VALUES (?, (SELECT ma_vai_tro FROM vaitro WHERE ten_vai_tro = ?), ?, 'x') "
                        + "RETURNING ma_tai_khoan",
                Long.class, personId, role, "lesion-location-test-" + personId);
    }

    private String tokenFor(long accountId, String role) {
        return jwtTokenProvider.generateToken(accountId, "0988000000", role);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        return call(request.contentType(MediaType.APPLICATION_JSON).content(body), token);
    }

    private String createBody(String extra) {
        return "{\"episode_id\":\"" + episodeId + "\",\"vi_tri_co_the\":\"Canh tay\"" + extra + "}";
    }

    private long createLocation(String extra) throws Exception {
        String json = call(post(BASE), owner, createBody(extra))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).path("data").path("location_id").asLong();
    }

    private ResultActions list(String token) throws Exception {
        return call(get(BASE).param("episode_id", String.valueOf(episodeId)), token);
    }

    private void givenPhotoOn(long locationId) {
        long recordId = jdbcTemplate.queryForObject(
                "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an) VALUES (?, 'MAN') RETURNING ma_ho_so",
                Long.class, ownerId);
        jdbcTemplate.update("INSERT INTO benhanmaydayman (ma_ho_so) VALUES (?)", recordId);
        long attachmentId = jdbcTemplate.queryForObject(
                "INSERT INTO tepdinhkem (ma_ho_so, ten_tep_goc, duong_dan_luu_tru) VALUES (?, 'a.jpg', 'a.jpg') "
                        + "RETURNING ma_tep_dinh_kem", Long.class, recordId);
        jdbcTemplate.update(
                "INSERT INTO anhchuptonthuong (ma_tep_dinh_kem, ma_dot_ton_thuong_da, ma_vi_tri_ton_thuong, "
                        + "thoi_diem_chup) VALUES (?, ?, ?, CURRENT_TIMESTAMP)", attachmentId, episodeId, locationId);
    }

    @Nested
    @DisplayName("LESION_CREATE_LESION_LOCATION")
    class Create {

        @Test
        @DisplayName("[Happy Path] Tạo đủ trường, trả 1001 và thêm một dòng đúng đợt")
        void createsLocation() throws Exception {
            call(post(BASE), owner, createBody("""
                    , "thoi_diem_xuat_hien": "2026-11-25T10:15:00+07:00",
                      "ten_thuoc_lien_quan": "Cetirizine",
                      "thoi_gian_dung_thuoc_truoc_khi_xuat_hien": "2",
                      "hoan_canh_xuat_hien": "Khác",
                      "hoan_canh_xuat_hien_khac": "Di mua lanh",
                      "don_vi_thoi_gian": "Day",
                      "truong_la": "bo qua"
                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.location_id").isString())
                    .andExpect(jsonPath("$.data.episode_id").value(String.valueOf(episodeId)))
                    .andExpect(jsonPath("$.data.vi_tri_co_the").value("Canh tay"))
                    .andExpect(jsonPath("$.data.thoi_diem_xuat_hien").isNotEmpty())
                    .andExpect(jsonPath("$.data.ten_thuoc_lien_quan").value("Cetirizine"))
                    .andExpect(jsonPath("$.data.thoi_gian_dung_thuoc_truoc_khi_xuat_hien").value("2"))
                    .andExpect(jsonPath("$.data.hoan_canh_xuat_hien").value("Khac"))
                    .andExpect(jsonPath("$.data.hoan_canh_xuat_hien_khac").value("Di mua lanh"))
                    .andExpect(jsonPath("$.data.don_vi_thoi_gian").value("day"))
                    .andExpect(jsonPath("$.data.thoi_diem_tao").isNotEmpty());

            assertEquals(1, jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM vitritonthuong WHERE ma_dot_ton_thuong_da = ?", Integer.class, episodeId));
        }

        @Test
        @DisplayName("[Happy Path] thoi_diem_tao trong response khớp đúng giá trị đã lưu trong database")
        void returnsStoredCreatedAt() throws Exception {
            String json = call(post(BASE), owner, createBody(""))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            var data = objectMapper.readTree(json).path("data");

            OffsetDateTime stored = jdbcTemplate.queryForObject(
                    "SELECT thoi_diem_tao FROM vitritonthuong WHERE ma_vi_tri_ton_thuong = ?",
                    OffsetDateTime.class, data.path("location_id").asLong());
            assertEquals(stored, OffsetDateTime.parse(data.path("thoi_diem_tao").asString()));
        }

        @Test
        @DisplayName("[Unhappy Path] Không body 2001, đợt không có 7001, vị trí rỗng 7005, Khác thiếu chi tiết 2003")
        void rejectsInvalidInput() throws Exception {
            call(post(BASE).contentType(MediaType.APPLICATION_JSON), owner)
                    .andExpect(jsonPath("$.code").value("2001"));
            call(post(BASE), owner, "{\"episode_id\":\"999999999\",\"vi_tri_co_the\":\"A\"}")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("7001"));
            call(post(BASE), owner, "{\"episode_id\":\"" + episodeId + "\",\"vi_tri_co_the\":\"   \"}")
                    .andExpect(jsonPath("$.code").value("7005"));
            call(post(BASE), owner, createBody(",\"hoan_canh_xuat_hien\":\"Khác\""))
                    .andExpect(jsonPath("$.code").value("2003"));
            call(post(BASE), owner, createBody(",\"don_vi_thoi_gian\":\"week\""))
                    .andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Exception Path] Bệnh nhân khác 3106, bác sĩ 403, tài khoản không tồn tại 3106")
        void enforcesOwnership() throws Exception {
            call(post(BASE), otherPatient, createBody(""))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));
            call(post(BASE), doctor, createBody("")).andExpect(status().isForbidden());
            call(post(BASE), tokenFor(999_999_999L, "benh_nhan"), createBody(""))
                    .andExpect(jsonPath("$.code").value("3106"));
        }

        // covers: AC-3
        @Test
        @DisplayName("[Happy Path] Chuỗi có khoảng trắng thừa được lưu đã cắt gọn, hai thời điểm tạo bằng nhau")
        void storesTrimmedValues() throws Exception {
            long id = createLocation(",\"ten_thuoc_lien_quan\":\"  Aspirin  \","
                    + "\"thoi_gian_dung_thuoc_truoc_khi_xuat_hien\":\"  2  \","
                    + "\"hoan_canh_xuat_hien\":\"  An uong  \"");

            assertEquals("Aspirin", column("ten_thuoc_lien_quan", id, String.class));
            assertEquals("2", column("thoi_gian_dung_thuoc_truoc_khi_xuat_hien", id, String.class));
            assertEquals("An uong", column("hoan_canh_xuat_hien", id, String.class));
            assertEquals(column("thoi_diem_tao", id, OffsetDateTime.class),
                    column("thoi_diem_cap_nhat", id, OffsetDateTime.class));
        }
    }

    @Nested
    @DisplayName("LESION_GET_LESION_LOCATIONS")
    class GetList {

        @Test
        @DisplayName("[Happy Path] Sắp theo thời điểm tăng dần, không có thời điểm ở cuối, bác sĩ và admin xem được")
        void listsInOrder() throws Exception {
            long noTime = createLocation("");
            long late = createLocation(",\"thoi_diem_xuat_hien\":\"2026-11-25T10:00:00+07:00\"");
            long early = createLocation(",\"thoi_diem_xuat_hien\":\"2026-11-20T10:00:00+07:00\"");
            long lateTie = createLocation(",\"thoi_diem_xuat_hien\":\"2026-11-25T10:00:00+07:00\"");

            list(owner)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.length()").value(4))
                    .andExpect(jsonPath("$.data[0].location_id").value(String.valueOf(early)))
                    .andExpect(jsonPath("$.data[1].location_id").value(String.valueOf(late)))
                    .andExpect(jsonPath("$.data[2].location_id").value(String.valueOf(lateTie)))
                    .andExpect(jsonPath("$.data[3].location_id").value(String.valueOf(noTime)));
            list(doctor).andExpect(jsonPath("$.data.length()").value(4));
            list(admin).andExpect(jsonPath("$.data.length()").value(4));
        }

        // covers: AC-1, AC-4
        @Test
        @DisplayName("[Happy Path] Danh sách chỉ gồm vị trí của đợt được hỏi")
        void listsOnlyRequestedEpisode() throws Exception {
            long first = createLocation("");
            long otherEpisode = givenEpisode(ownerId);
            call(post(BASE), owner, "{\"episode_id\":\"" + otherEpisode + "\",\"vi_tri_co_the\":\"Lung\"}")
                    .andExpect(status().isCreated());

            list(owner)
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].location_id").value(String.valueOf(first)));
            call(get(BASE).param("episode_id", String.valueOf(otherEpisode)), owner)
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].vi_tri_co_the").value("Lung"));
        }

        @Test
        @DisplayName("[Alternate Path] Đợt chưa có vị trí trả mảng rỗng")
        void listsEmpty() throws Exception {
            list(owner).andExpect(jsonPath("$.data.length()").value(0));
        }

        @Test
        @DisplayName("[Exception Path] Bệnh nhân khác 3106, điều dưỡng 403, thiếu hoặc sai episode_id")
        void enforcesAccess() throws Exception {
            list(otherPatient).andExpect(jsonPath("$.code").value("3106"));
            call(get(BASE), nurse)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3102"));
            call(get(BASE), owner).andExpect(jsonPath("$.code").value("2001"));
            call(get(BASE).param("episode_id", ""), owner).andExpect(jsonPath("$.code").value("2001"));
            call(get(BASE).param("episode_id", "abc"), owner).andExpect(jsonPath("$.code").value("2003"));
            call(get(BASE).param("episode_id", "999999999"), owner).andExpect(jsonPath("$.code").value("7001"));
        }
    }

    @Nested
    @DisplayName("LESION_EDIT_LESION_LOCATION")
    class Edit {

        @Test
        @DisplayName("[Happy Path] Xóa trường chữ bằng chuỗi rỗng, bỏ qua episode_id, đổi hoàn cảnh xóa chi tiết cũ")
        void editsLocation() throws Exception {
            long id = createLocation(",\"ten_thuoc_lien_quan\":\"Aspirin\",\"hoan_canh_xuat_hien\":\"Khac\","
                    + "\"hoan_canh_xuat_hien_khac\":\"Stress\"");

            call(put(BASE + "/" + id), owner, "{\"ten_thuoc_lien_quan\":\"\",\"episode_id\":\"999999999\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.ten_thuoc_lien_quan").doesNotExist())
                    .andExpect(jsonPath("$.data.episode_id").value(String.valueOf(episodeId)))
                    .andExpect(jsonPath("$.data.hoan_canh_xuat_hien_khac").value("Stress"));
            call(put(BASE + "/" + id), owner, "{\"hoan_canh_xuat_hien\":\"\"}")
                    .andExpect(jsonPath("$.data.hoan_canh_xuat_hien").doesNotExist())
                    .andExpect(jsonPath("$.data.hoan_canh_xuat_hien_khac").doesNotExist());
            call(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON), owner)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.vi_tri_co_the").value("Canh tay"));
        }

        @Test
        @DisplayName("[Alternate Path] thoi_diem_xuat_hien gửi chuỗi rỗng thì giữ nguyên giá trị đang lưu")
        void keepsOnsetOnEmptyString() throws Exception {
            long id = createLocation(",\"thoi_diem_xuat_hien\":\"2026-11-25T10:00:00+07:00\"");

            call(put(BASE + "/" + id), owner, "{\"thoi_diem_xuat_hien\":\"\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.thoi_diem_xuat_hien").isNotEmpty());
        }

        // covers: AC-5
        @Test
        @DisplayName("[Alternate Path] Không gửi trường nào thì không ghi, gửi lại giá trị cũ thì đổi thoi_diem_cap_nhat")
        void updatesTimestampOnlyOnWrite() throws Exception {
            long id = createLocation("");
            OffsetDateTime createdAt = column("thoi_diem_tao", id, OffsetDateTime.class);
            OffsetDateTime before = column("thoi_diem_cap_nhat", id, OffsetDateTime.class);

            call(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON), owner).andExpect(status().isOk());
            call(put(BASE + "/" + id), owner, "{\"vi_tri_co_the\":null}").andExpect(status().isOk());
            assertEquals(before, column("thoi_diem_cap_nhat", id, OffsetDateTime.class));

            call(put(BASE + "/" + id), owner, "{\"vi_tri_co_the\":\"Canh tay\"}").andExpect(status().isOk());
            assertTrue(column("thoi_diem_cap_nhat", id, OffsetDateTime.class).isAfter(before));
            assertEquals(createdAt, column("thoi_diem_tao", id, OffsetDateTime.class));
        }

        @Test
        @DisplayName("[Exception Path] Người khác 3106, bác sĩ 403, id không có 7002, id sai dạng 2003")
        void enforcesRules() throws Exception {
            long id = createLocation("");

            call(put(BASE + "/" + id), otherPatient, "{}").andExpect(jsonPath("$.code").value("3106"));
            call(put(BASE + "/" + id), doctor, "{}").andExpect(status().isForbidden());
            call(put(BASE + "/" + id), admin, "{}").andExpect(status().isForbidden());
            call(put(BASE + "/" + id), nurse, "{}").andExpect(status().isForbidden());
            call(put(BASE + "/999999999"), owner, "{}").andExpect(jsonPath("$.code").value("7002"));
            call(put(BASE + "/abc"), owner, "{}").andExpect(jsonPath("$.code").value("2003"));
            call(put(BASE + "/" + id), owner, "{\"vi_tri_co_the\":\"\"}")
                    .andExpect(jsonPath("$.code").value("7005"));
        }
    }

    @Nested
    @DisplayName("LESION_DELETE_LESION_LOCATION")
    class Delete {

        @Test
        @DisplayName("[Happy Path] Xóa vị trí không có ảnh")
        void deletesLocation() throws Exception {
            long id = createLocation("");

            call(delete(BASE + "/" + id), owner)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Xóa vị trí thành công"));
            call(delete(BASE + "/" + id), owner).andExpect(jsonPath("$.code").value("7002"));
        }

        @Test
        @DisplayName("[Unhappy Path] Vị trí còn ảnh trả 7009 với thông báo về vị trí")
        void rejectsLocationWithPhoto() throws Exception {
            long id = createLocation("");
            givenPhotoOn(id);

            call(delete(BASE + "/" + id), owner)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("7009"))
                    .andExpect(jsonPath("$.message").value("Vị trí tổn thương vẫn còn ảnh đính kèm"));
        }

        // covers: AC-6
        @Test
        @DisplayName("[Alternate Path] Gỡ ảnh khỏi vị trí rồi thì xóa được")
        void deletesAfterPhotoRemoved() throws Exception {
            long id = createLocation("");
            givenPhotoOn(id);
            call(delete(BASE + "/" + id), owner).andExpect(jsonPath("$.code").value("7009"));

            jdbcTemplate.update("DELETE FROM anhchuptonthuong WHERE ma_vi_tri_ton_thuong = ?", id);

            call(delete(BASE + "/" + id), owner)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
            assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM vitritonthuong WHERE ma_vi_tri_ton_thuong = ?", Integer.class, id));
        }

        // covers: AC-6
        @Test
        @DisplayName("[Exception Path] Admin và điều dưỡng bị 403, id sai dạng 2003")
        void blocksStaffAndBadId() throws Exception {
            long id = createLocation("");

            call(delete(BASE + "/" + id), admin).andExpect(status().isForbidden());
            call(delete(BASE + "/" + id), nurse).andExpect(status().isForbidden());
            call(delete(BASE + "/abc"), owner).andExpect(jsonPath("$.code").value("2003"));
        }

        @Test
        @DisplayName("[Exception Path] Người khác 3106, bác sĩ 403")
        void enforcesOwnership() throws Exception {
            long id = createLocation("");

            call(delete(BASE + "/" + id), otherPatient).andExpect(jsonPath("$.code").value("3106"));
            call(delete(BASE + "/" + id), doctor).andExpect(status().isForbidden());
        }
    }
}
