package com.example.drmayday.features.lesion;

import com.example.drmayday.features.security.JwtTokenProvider;
import jakarta.persistence.EntityManager;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lesion photo APIs through the real security filter chain against PostgreSQL. Every test creates its
 * own accounts and rolls back. All requests share one persistence context, so it is flushed and
 * cleared before each request, as a production request would start empty.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LesionPhotoApiIntegrationTest {

    private static final String BASE = "/api/v1/lesion-photos";
    private static final String URL = "http://files.test/a.jpg";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EntityManager entityManager;

    private long ownerId;
    private String owner;
    private String otherPatient;
    private String doctor;
    private long doctorAccountId;
    private String admin;
    private String nurse;
    private long episodeId;
    private long locationId;
    private long recordId;
    private long attachmentId;

    @BeforeEach
    void setUp() {
        ownerId = givenPatient();
        owner = tokenFor(givenAccount(ownerId, "benh_nhan"), "benh_nhan");
        otherPatient = tokenFor(givenAccount(givenPatient(), "benh_nhan"), "benh_nhan");
        doctorAccountId = givenAccount(givenPerson(), "bac_si");
        doctor = tokenFor(doctorAccountId, "bac_si");
        admin = tokenFor(givenAccount(givenPerson(), "admin"), "admin");
        nurse = tokenFor(givenAccount(givenPerson(), "dieu_duong"), "dieu_duong");
        episodeId = givenEpisode(ownerId);
        locationId = givenLocation(episodeId);
        recordId = givenRecord(ownerId);
        attachmentId = givenAttachment(recordId, "IMAGE");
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
                Long.class, personId, role, "lesion-photo-test-" + personId);
    }

    private long givenEpisode(long patientId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO dottonthuongda (ma_benh_nhan, ten_dot_ton_thuong_da) VALUES (?, 'Dot test') "
                        + "RETURNING ma_dot_ton_thuong_da", Long.class, patientId);
    }

    private long givenLocation(long episode) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO vitritonthuong (ma_dot_ton_thuong_da, vi_tri_co_the) VALUES (?, 'Canh tay') "
                        + "RETURNING ma_vi_tri_ton_thuong", Long.class, episode);
    }

    private long givenRecord(long patientId) {
        long id = jdbcTemplate.queryForObject(
                "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an) VALUES (?, 'MAN') RETURNING ma_ho_so",
                Long.class, patientId);
        jdbcTemplate.update("INSERT INTO benhanmaydayman (ma_ho_so) VALUES (?)", id);
        return id;
    }

    private long givenAttachment(long record, String mediaType) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO tepdinhkem (ma_ho_so, ten_tep_goc, duong_dan_luu_tru, duong_dan_url, loai_phuong_tien) "
                        + "VALUES (?, 'a.jpg', 'a.jpg', ?, ?) RETURNING ma_tep_dinh_kem",
                Long.class, record, URL, mediaType);
    }

    private String tokenFor(long accountId, String role) {
        return jwtTokenProvider.generateToken(accountId, "0988000000", role);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        return call(request.contentType(MediaType.APPLICATION_JSON).content(body), token);
    }

    private static String past(int days) {
        return OffsetDateTime.now(ZoneOffset.ofHours(7)).minusDays(days).truncatedTo(ChronoUnit.SECONDS).toString();
    }

    private String body(long attachment, String parents, String extra) {
        return "{\"attachment_id\":\"" + attachment + "\",\"captured_at\":\"" + past(1) + "\"," + parents
                + extra + "}";
    }

    private String inEpisode() {
        return "\"episode_id\":\"" + episodeId + "\"";
    }

    private String atLocation() {
        return "\"location_id\":\"" + locationId + "\"";
    }

    private JsonNode create(String json) throws Exception {
        String response = call(post(BASE), owner, json)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data");
    }

    private long createPhoto(String parents, String takenAt) throws Exception {
        return create("{\"attachment_id\":\"" + attachmentId + "\",\"captured_at\":\"" + takenAt + "\","
                + parents + "}").path("photo_id").asLong();
    }

    private int count(String table, String key, long id) {
        entityManager.flush();
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM " + table + " WHERE " + key + " = ?", Integer.class, id);
    }

    private ResultActions listByEpisode(String token) throws Exception {
        return call(get(BASE).param("episode_id", String.valueOf(episodeId)), token);
    }

    private Map<String, Object> row(long id) {
        entityManager.flush();
        return jdbcTemplate.queryForMap("SELECT * FROM anhchuptonthuong WHERE ma_anh = ?", id);
    }

    private static void assertColumns(Map<String, Object> row, String milestone, int itch, int pain, int burning,
                                      int wheal, String auas, String url) {
        assertEquals(milestone, row.get("moc_tien_trien"));
        assertEquals(itch, ((Number) row.get("diem_ngua_nrs")).intValue());
        assertEquals(pain, ((Number) row.get("diem_dau_nrs")).intValue());
        assertEquals(burning, ((Number) row.get("diem_bong_rat_nrs")).intValue());
        assertEquals(wheal, ((Number) row.get("so_luong_not_san")).intValue());
        assertEquals(new BigDecimal(auas), row.get("chi_so_auas_cuc_bo"));
        assertEquals(url, row.get("url_anh"));
    }

    @Nested
    @DisplayName("LESION_CREATE_LESION_PHOTO")
    class Create {

        // covers: AC-1, AC-3
        @Test
        @DisplayName("[Happy Path] Creates a location-linked photo and returns its episode and file URL")
        void createsFromLocation() throws Exception {
            call(post(BASE), owner, body(attachmentId, atLocation(), """
                    , "progression_stage": " start ", "diem_ngua_nrs": 3.0, "diem_dau_nrs": 0,
                      "diem_bong_rat_nrs": 10, "wheal_count": 12, "local_auas_index": 3.1,
                      "photo_url": "https://example.com/x.jpg", "truong_la": "bo qua"
                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.photo_id").isNumber())
                    .andExpect(jsonPath("$.data.attachment_id").value(attachmentId))
                    .andExpect(jsonPath("$.data.episode_id").value(episodeId))
                    .andExpect(jsonPath("$.data.location_id").value(locationId))
                    .andExpect(jsonPath("$.data.progression_stage").value("start"))
                    .andExpect(jsonPath("$.data.diem_ngua_nrs").value(3))
                    .andExpect(jsonPath("$.data.diem_bong_rat_nrs").value(10))
                    .andExpect(jsonPath("$.data.wheal_count").value(12))
                    .andExpect(jsonPath("$.data.local_auas_index").value(3.1))
                    .andExpect(jsonPath("$.data.created_at").isNotEmpty())
                    .andExpect(jsonPath("$.data.attachment.attachment_id").value(attachmentId))
                    .andExpect(jsonPath("$.data.attachment.file_url").value(URL));

            assertEquals(1, count("anhchuptonthuong", "ma_dot_ton_thuong_da", episodeId));
        }

        // covers: AC-3
        @Test
        @DisplayName("[Alternate Path] Creates episode-only photos and reuses an attachment")
        void createsFromEpisode() throws Exception {
            JsonNode first = create(body(attachmentId, inEpisode(), ""));
            create(body(attachmentId, inEpisode() + "," + atLocation(), ""));

            assertTrue(first.path("location_id").isMissingNode());
            assertTrue(first.path("progression_stage").isMissingNode());
            assertEquals(2, count("anhchuptonthuong", "ma_tep_dinh_kem", attachmentId));
        }

        // covers: AC-1
        @Test
        @DisplayName("[Happy Path] captured_at trong response tạo khớp đúng giá trị danh sách đọc lại")
        void returnsStoredTime() throws Exception {
            JsonNode created = create("{\"attachment_id\":\"" + attachmentId + "\","
                    + "\"captured_at\":\"2026-01-02T10:00:00.123456789+07:00\"," + inEpisode() + "}");

            String json = listByEpisode(owner).andReturn().getResponse().getContentAsString();
            JsonNode listed = objectMapper.readTree(json).path("data").get(0);

            assertEquals("2026-01-02T03:00:00.123456Z", created.path("captured_at").asString());
            assertEquals(OffsetDateTime.parse(created.path("captured_at").asString()).toInstant(),
                    OffsetDateTime.parse(listed.path("captured_at").asString()).toInstant());
        }

        // covers: AC-2
        @Test
        @DisplayName("[Unhappy Path] Rejects missing fields, malformed ids, missing parents, and unknown parents")
        void rejectsBadRequests() throws Exception {
            call(post(BASE).contentType(MediaType.APPLICATION_JSON), owner)
                    .andExpect(jsonPath("$.code").value("2001"));
            call(post(BASE), owner, "{\"attachment_id\":\"abc\"}").andExpect(jsonPath("$.code").value("2001"));
            call(post(BASE), owner, "{\"attachment_id\":\"abc\",\"captured_at\":\"" + past(1) + "\"}")
                    .andExpect(jsonPath("$.code").value("2003"));
            call(post(BASE), owner, "{\"attachment_id\":\"" + attachmentId + "\",\"captured_at\":\""
                    + past(1) + "\"}").andExpect(jsonPath("$.code").value("7008"));
            call(post(BASE), owner, "{\"attachment_id\":\"" + attachmentId
                    + "\",\"captured_at\":\"2026-01-02T10:00:00\"," + inEpisode() + "}")
                    .andExpect(jsonPath("$.code").value("2003"));
            call(post(BASE), owner, body(999_999_999L, inEpisode(), ""))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("6005"));
            call(post(BASE), owner, body(attachmentId, "\"episode_id\":\"999999999\"", ""))
                    .andExpect(jsonPath("$.code").value("7001"));
            call(post(BASE), owner, body(attachmentId, "\"location_id\":\"999999999\"", ""))
                    .andExpect(jsonPath("$.code").value("7002"));
        }

        // covers: AC-2
        @Test
        @DisplayName("[Unhappy Path] Rejects non-image attachments and locations outside the episode")
        void rejectsWrongFileAndMismatch() throws Exception {
            call(post(BASE), owner, body(givenAttachment(recordId, "DOCUMENT"), inEpisode(), ""))
                    .andExpect(jsonPath("$.code").value("6001"))
                    .andExpect(jsonPath("$.message").value("attachment must be an image"));
            call(post(BASE), owner, body(givenAttachment(recordId, null), inEpisode(), ""))
                    .andExpect(jsonPath("$.code").value("6001"));
            long otherLocation = givenLocation(givenEpisode(ownerId));
            call(post(BASE), owner,
                    body(attachmentId, inEpisode() + ",\"location_id\":\"" + otherLocation + "\"", ""))
                    .andExpect(jsonPath("$.code").value("2003"))
                    .andExpect(jsonPath("$.message").value("location_id does not belong to episode_id"));
        }

        // covers: AC-4
        @Test
        @DisplayName("[Unhappy Path] Returns field-specific error codes without inserting a photo")
        void rejectsBadFields() throws Exception {
            String[][] cases = {
                    {"\"diem_ngua_nrs\":12", "7007"},
                    {"\"diem_ngua_nrs\":12.5", "7007"},
                    {"\"diem_ngua_nrs\":1e1000000", "7007"},
                    {"\"diem_ngua_nrs\":3.5", "2003"},
                    {"\"wheal_count\":-1", "7007"},
                    {"\"wheal_count\":2147483648", "2003"},
                    {"\"progression_stage\":\"Peak\"", "7006"},
                    {"\"local_auas_index\":1.234", "2003"},
                    {"\"local_auas_index\":1000", "2003"},
                    {"\"photo_url\":\"javascript:alert(1)\"", "2003"},
            };
            for (String[] example : cases) {
                call(post(BASE), owner, body(attachmentId, inEpisode(), "," + example[0]))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value(example[1]));
            }
            call(post(BASE), owner, "{\"attachment_id\":\"" + attachmentId + "\",\"captured_at\":\""
                    + OffsetDateTime.now().plusHours(1) + "\"," + inEpisode() + "}")
                    .andExpect(jsonPath("$.code").value("2003"))
                    .andExpect(jsonPath("$.message").value("captured_at must not be in the future"));

            assertEquals(0, count("anhchuptonthuong", "ma_tep_dinh_kem", attachmentId));
        }

        // covers: AC-2, AC-8
        @Test
        @DisplayName("[Exception Path] Denies foreign resources, doctors, and unknown patient accounts")
        void enforcesOwnership() throws Exception {
            long otherPatientId = givenPatient();
            long foreignAttachment = givenAttachment(givenRecord(otherPatientId), "IMAGE");
            long foreignEpisode = givenEpisode(otherPatientId);

            call(post(BASE), owner, body(foreignAttachment, inEpisode(), ""))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));
            call(post(BASE), owner, body(attachmentId, "\"episode_id\":\"" + foreignEpisode + "\"", ""))
                    .andExpect(jsonPath("$.code").value("3106"));
            call(post(BASE), owner,
                    body(attachmentId, "\"location_id\":\"" + givenLocation(foreignEpisode) + "\"", ""))
                    .andExpect(jsonPath("$.code").value("3106"));
            call(post(BASE), otherPatient, body(attachmentId, inEpisode(), ""))
                    .andExpect(jsonPath("$.code").value("3106"));
            call(post(BASE), tokenFor(999_999_999L, "benh_nhan"), body(attachmentId, inEpisode(), ""))
                    .andExpect(jsonPath("$.code").value("3106"));
            call(post(BASE), doctor, body(attachmentId, inEpisode(), "")).andExpect(status().isForbidden());
            call(post(BASE), admin, body(attachmentId, inEpisode(), "")).andExpect(status().isForbidden());
            call(post(BASE), nurse, body(attachmentId, inEpisode(), "")).andExpect(status().isForbidden());
        }

        // covers: AC-8
        @Test
        @DisplayName("[Happy Path] Links an image uploaded by a doctor to the patient's episode")
        void attachesFileUploadedByDoctor() throws Exception {
            jdbcTemplate.update("UPDATE tepdinhkem SET ma_tai_khoan = ? WHERE ma_tep_dinh_kem = ?",
                    doctorAccountId, attachmentId);

            call(post(BASE), owner, body(attachmentId, inEpisode(), ""))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));
        }

        // covers: AC-1, AC-4
        @Test
        @DisplayName("[Happy Path] Persists every supplied photo field to its database column")
        void storesEveryColumn() throws Exception {
            long id = create(body(attachmentId, atLocation(), """
                    , "progression_stage": "start", "diem_ngua_nrs": 1, "diem_dau_nrs": 2, "diem_bong_rat_nrs": 3,
                      "wheal_count": 4, "local_auas_index": 5.25, "photo_url": "http://a.test/1"
                    """)).path("photo_id").asLong();

            assertColumns(row(id), "start", 1, 2, 3, 4, "5.25", "http://a.test/1");
        }

        // covers: AC-8
        @Test
        @DisplayName("[Exception Path] Returns 401 without inserting when no token is supplied")
        void requiresToken() throws Exception {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content(body(attachmentId, inEpisode(), "")))
                    .andExpect(status().isUnauthorized());

            assertEquals(0, count("anhchuptonthuong", "ma_tep_dinh_kem", attachmentId));
        }
    }

    @Nested
    @DisplayName("LESION_GET_LESION_PHOTOS")
    class GetList {

        // covers: AC-5
        @Test
        @DisplayName("[Happy Path] Includes location-linked photos and sorts by captured_at then photo_id")
        void listsInOrder() throws Exception {
            long late = createPhoto(inEpisode(), past(1));
            long early = createPhoto(atLocation(), past(9));
            String same = past(5);
            long middle = createPhoto(inEpisode(), same);
            long middleTie = createPhoto(atLocation(), same);

            listByEpisode(owner)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.length()").value(4))
                    .andExpect(jsonPath("$.data[0].photo_id").value(early))
                    .andExpect(jsonPath("$.data[1].photo_id").value(middle))
                    .andExpect(jsonPath("$.data[2].photo_id").value(middleTie))
                    .andExpect(jsonPath("$.data[3].photo_id").value(late))
                    .andExpect(jsonPath("$.data[0].attachment.file_url").value(URL));
            call(get(BASE).param("location_id", String.valueOf(locationId)), owner)
                    .andExpect(jsonPath("$.data.length()").value(2))
                    .andExpect(jsonPath("$.data[0].photo_id").value(early))
                    .andExpect(jsonPath("$.data[1].photo_id").value(middleTie));
            call(get(BASE).param("location_id", String.valueOf(locationId))
                    .param("episode_id", String.valueOf(episodeId)), owner)
                    .andExpect(jsonPath("$.data.length()").value(2));
            listByEpisode(doctor).andExpect(jsonPath("$.data.length()").value(4));
            listByEpisode(admin).andExpect(jsonPath("$.data.length()").value(4));
            call(get(BASE).param("location_id", String.valueOf(locationId)), doctor)
                    .andExpect(jsonPath("$.data.length()").value(2));
        }

        // covers: AC-5
        @Test
        @DisplayName("[Alternate Path] Returns an empty array when the episode has no photos")
        void listsEmpty() throws Exception {
            listByEpisode(owner)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(0));
        }

        // covers: AC-5
        @Test
        @DisplayName("[Exception Path] Validates filters and denies missing resources, foreign patients, and nurses")
        void enforcesRules() throws Exception {
            call(get(BASE), owner).andExpect(jsonPath("$.code").value("2001"));
            call(get(BASE).param("episode_id", "").param("location_id", " "), owner)
                    .andExpect(jsonPath("$.code").value("2001"));
            call(get(BASE).param("episode_id", "abc"), owner).andExpect(jsonPath("$.code").value("2003"));
            call(get(BASE).param("episode_id", "999999999"), owner).andExpect(jsonPath("$.code").value("7001"));
            call(get(BASE).param("location_id", "999999999"), owner).andExpect(jsonPath("$.code").value("7002"));
            call(get(BASE).param("episode_id", String.valueOf(givenEpisode(ownerId)))
                    .param("location_id", String.valueOf(locationId)), owner)
                    .andExpect(jsonPath("$.code").value("2003"));
            listByEpisode(otherPatient).andExpect(jsonPath("$.code").value("3106"));
            call(get(BASE).param("location_id", String.valueOf(locationId)), otherPatient)
                    .andExpect(jsonPath("$.code").value("3106"));
            call(get(BASE), nurse)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3102"));
        }

        // covers: AC-8
        @Test
        @DisplayName("[Exception Path] Returns 401 when no token is supplied")
        void requiresToken() throws Exception {
            mockMvc.perform(get(BASE).param("episode_id", String.valueOf(episodeId)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("LESION_EDIT_LESION_PHOTO")
    class Edit {

        // covers: AC-6
        @Test
        @DisplayName("[Happy Path] Đổi progression_stage, xóa photo_url bằng chuỗi rỗng, bỏ qua episode_id")
        void editsPhoto() throws Exception {
            long id = create(body(attachmentId, atLocation(),
                    ",\"progression_stage\":\"start\",\"photo_url\":\"http://a.test/1\",\"diem_ngua_nrs\":4"))
                    .path("photo_id").asLong();

            call(put(BASE + "/" + id), owner,
                    "{\"progression_stage\":\"peak\",\"photo_url\":\"\",\"episode_id\":\"999999999\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.progression_stage").value("peak"))
                    .andExpect(jsonPath("$.data.photo_url").doesNotExist())
                    .andExpect(jsonPath("$.data.diem_ngua_nrs").value(4))
                    .andExpect(jsonPath("$.data.episode_id").value(episodeId))
                    .andExpect(jsonPath("$.data.location_id").value(locationId))
                    .andExpect(jsonPath("$.data.attachment.file_url").value(URL));
            listByEpisode(owner)
                    .andExpect(jsonPath("$.data[0].progression_stage").value("peak"))
                    .andExpect(jsonPath("$.data[0].photo_url").doesNotExist());
        }

        // covers: AC-6
        @Test
        @DisplayName("[Alternate Path] Skips empty updates and changes updated_at when a field is supplied")
        void writesOnlyWhenSent() throws Exception {
            long id = createPhoto(inEpisode(), past(1));
            String query = "SELECT thoi_diem_cap_nhat FROM anhchuptonthuong WHERE ma_anh = ?";
            OffsetDateTime before = jdbcTemplate.queryForObject(query, OffsetDateTime.class, id);

            call(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON), owner).andExpect(status().isOk());
            call(put(BASE + "/" + id), owner, "{\"diem_ngua_nrs\":null}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.attachment.file_url").value(URL));
            entityManager.flush();
            assertEquals(before, jdbcTemplate.queryForObject(query, OffsetDateTime.class, id));

            call(put(BASE + "/" + id), owner, "{\"wheal_count\":2}").andExpect(status().isOk());
            entityManager.flush();
            assertTrue(jdbcTemplate.queryForObject(query, OffsetDateTime.class, id).isAfter(before));
        }

        // covers: AC-6
        @Test
        @DisplayName("[Exception Path] Validates ids and fields, denies foreign access, and rejects photos without episodes")
        void enforcesRules() throws Exception {
            long id = createPhoto(inEpisode(), past(1));

            call(put(BASE + "/abc"), owner, "{}").andExpect(jsonPath("$.code").value("2003"));
            call(put(BASE + "/999999999"), owner, "{}").andExpect(jsonPath("$.code").value("7003"));
            call(put(BASE + "/" + id), otherPatient, "{}").andExpect(jsonPath("$.code").value("3106"));
            call(put(BASE + "/" + id), doctor, "{}").andExpect(status().isForbidden());
            call(put(BASE + "/" + id), admin, "{}").andExpect(status().isForbidden());
            call(put(BASE + "/" + id), nurse, "{}").andExpect(status().isForbidden());
            call(put(BASE + "/" + id), owner, "{\"progression_stage\":\"end\"}")
                    .andExpect(jsonPath("$.code").value("7006"));
            call(put(BASE + "/" + id), owner, "{\"diem_dau_nrs\":-1}")
                    .andExpect(jsonPath("$.code").value("7007"));

            jdbcTemplate.update("UPDATE anhchuptonthuong SET ma_dot_ton_thuong_da = NULL WHERE ma_anh = ?", id);
            call(put(BASE + "/" + id), owner, "{}").andExpect(jsonPath("$.code").value("3106"));
        }

        // covers: AC-6
        @Test
        @DisplayName("[Happy Path] Persists all editable fields without changing the attachment or location")
        void editsEveryColumn() throws Exception {
            long id = createPhoto(atLocation(), past(1));

            call(put(BASE + "/" + id), owner, """
                    { "captured_at": "2026-01-02T10:00:00+07:00", "progression_stage": "normal",
                      "diem_ngua_nrs": 6, "diem_dau_nrs": 7, "diem_bong_rat_nrs": 8, "wheal_count": 9,
                      "local_auas_index": 10, "photo_url": "https://a.test/2" }
                    """)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.captured_at").value("2026-01-02T03:00:00Z"))
                    .andExpect(jsonPath("$.data.diem_dau_nrs").value(7));

            Map<String, Object> edited = row(id);
            assertColumns(edited, "normal", 6, 7, 8, 9, "10.00", "https://a.test/2");
            assertEquals(OffsetDateTime.parse("2026-01-02T03:00:00Z").toInstant(),
                    ((java.sql.Timestamp) edited.get("thoi_diem_chup")).toInstant());
            assertEquals(attachmentId, ((Number) edited.get("ma_tep_dinh_kem")).longValue());
            assertEquals(locationId, ((Number) edited.get("ma_vi_tri_ton_thuong")).longValue());
        }

        // covers: AC-8
        @Test
        @DisplayName("[Exception Path] Returns 401 when no token is supplied")
        void requiresToken() throws Exception {
            mockMvc.perform(put(BASE + "/1")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("LESION_DELETE_LESION_PHOTO")
    class Delete {

        // covers: AC-7
        @Test
        @DisplayName("[Happy Path] Deletes the photo but retains its attachment")
        void deletesPhotoOnly() throws Exception {
            long id = createPhoto(atLocation(), past(1));

            call(delete(BASE + "/" + id), owner)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Xóa ảnh tổn thương thành công"))
                    .andExpect(jsonPath("$.data").doesNotExist());

            assertEquals(0, count("anhchuptonthuong", "ma_anh", id));
            assertEquals(1, count("tepdinhkem", "ma_tep_dinh_kem", attachmentId));
            call(delete(BASE + "/" + id), owner)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("7003"));
        }

        // covers: AC-7
        @Test
        @DisplayName("[Exception Path] Denies foreign users and staff and rejects malformed photo ids")
        void enforcesRules() throws Exception {
            long id = createPhoto(inEpisode(), past(1));

            call(delete(BASE + "/" + id), otherPatient).andExpect(jsonPath("$.code").value("3106"));
            call(delete(BASE + "/" + id), doctor).andExpect(status().isForbidden());
            call(delete(BASE + "/" + id), admin).andExpect(status().isForbidden());
            call(delete(BASE + "/" + id), nurse).andExpect(status().isForbidden());
            call(delete(BASE + "/abc"), owner).andExpect(jsonPath("$.code").value("2003"));
            assertEquals(1, count("anhchuptonthuong", "ma_anh", id));
        }

        // covers: AC-8
        @Test
        @DisplayName("[Exception Path] Returns 401 when no token is supplied")
        void requiresToken() throws Exception {
            mockMvc.perform(delete(BASE + "/1")).andExpect(status().isUnauthorized());
        }
    }
}
