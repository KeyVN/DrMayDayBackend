package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.entity.LesionPhoto;
import com.example.drmayday.repository.LesionPhotoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that the constraint names from sql/init.sql survive the real PostgreSQL and Hibernate chain.
 * Each test ends on one failed statement, which aborts the transaction, then rolls back.
 */
// covers: AC-9
@SpringBootTest
@Transactional
class LesionSqlErrorsDatabaseTest {

    private static final long MISSING_ID = 999_999_999L;

    @Autowired private LesionPhotoRepository lesionPhotoRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private long patientId;

    private long givenEpisode() {
        if (patientId == 0) {
            patientId = jdbcTemplate.queryForObject(
                    "INSERT INTO nguoi (ho_ten, so_dien_thoai) VALUES ('Nguoi test', '0988000000') RETURNING ma_nguoi",
                    Long.class);
            jdbcTemplate.update("INSERT INTO benhnhan (ma_benh_nhan) VALUES (?)", patientId);
        }
        return jdbcTemplate.queryForObject(
                "INSERT INTO dottonthuongda (ma_benh_nhan, ten_dot_ton_thuong_da) VALUES (?, 'Dot test') "
                        + "RETURNING ma_dot_ton_thuong_da", Long.class, patientId);
    }

    private long givenAttachment() {
        long recordId = jdbcTemplate.queryForObject(
                "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an) VALUES (?, 'MAN') RETURNING ma_ho_so",
                Long.class, patientId);
        jdbcTemplate.update("INSERT INTO benhanmaydayman (ma_ho_so) VALUES (?)", recordId);
        return jdbcTemplate.queryForObject(
                "INSERT INTO tepdinhkem (ma_ho_so, ten_tep_goc, duong_dan_luu_tru) VALUES (?, 'a.jpg', 'a.jpg') "
                        + "RETURNING ma_tep_dinh_kem", Long.class, recordId);
    }

    private String violatedConstraint(long attachmentId, long episodeId, Long locationId) {
        OffsetDateTime now = OffsetDateTime.now();
        LesionPhoto photo = LesionPhoto.builder()
                .attachmentId(attachmentId)
                .skinLesionEpisodeId(episodeId)
                .lesionLocationId(locationId)
                .photographedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .build();
        return LesionSqlErrors.constraintName(assertThrows(DataIntegrityViolationException.class,
                () -> lesionPhotoRepository.saveAndFlush(photo)));
    }

    @Nested
    @DisplayName("constraintName")
    class ConstraintName {

        @Test
        @DisplayName("[Exception Path] Database thật trả đúng tên constraint khi tệp không còn")
        void reportsAttachmentConstraint() {
            assertEquals("fk_anhtonthuong_tepdinhkem", violatedConstraint(MISSING_ID, givenEpisode(), null));
        }

        @Test
        @DisplayName("[Exception Path] Database thật trả đúng tên constraint khi vị trí không thuộc đợt")
        void reportsSameEpisodeConstraint() {
            long episodeId = givenEpisode();
            long locationId = jdbcTemplate.queryForObject(
                    "INSERT INTO vitritonthuong (ma_dot_ton_thuong_da, vi_tri_co_the) VALUES (?, 'Canh tay') "
                            + "RETURNING ma_vi_tri_ton_thuong", Long.class, episodeId);
            long otherEpisodeId = givenEpisode();

            assertEquals("fk_anh_vitri_cung_dot",
                    violatedConstraint(givenAttachment(), otherEpisodeId, locationId));
        }

        @Test
        @DisplayName("[Exception Path] Database thật trả đúng tên constraint khi đợt không còn")
        void reportsEpisodeConstraint() {
            givenEpisode();

            assertEquals("fk_anhtonthuong_dottonthuongda", violatedConstraint(givenAttachment(), MISSING_ID, null));
        }

        @Test
        @DisplayName("[Exception Path] Vị trí không còn thì database báo một trong hai constraint của vị trí")
        void reportsLocationConstraint() {
            long episodeId = givenEpisode();

            String constraint = violatedConstraint(givenAttachment(), episodeId, MISSING_ID);

            // Both foreign keys on the location are violated at once, the spec accepts either
            assertTrue(Set.of("fk_anhtonthuong_vitritonthuong", "fk_anh_vitri_cung_dot").contains(constraint),
                    constraint);
        }
    }
}
