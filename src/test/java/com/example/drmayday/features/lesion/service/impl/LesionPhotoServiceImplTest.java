package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.LesionLocation;
import com.example.drmayday.entity.LesionPhoto;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.lesion.dto.CreateLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.LesionPhotoResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionPhotoRequest;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.LesionLocationRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.SkinLesionEpisodeRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LesionPhotoServiceImplTest {

    // The account id and the person id differ on purpose: mixing them up must fail a test
    private static final long ACCOUNT_ID = 50L;
    private static final long PERSON_ID = 7L;
    private static final long EPISODE_ID = 11L;
    private static final long LOCATION_ID = 31L;
    private static final long ATTACHMENT_ID = 41L;
    private static final long RECORD_ID = 61L;
    private static final long PHOTO_ID = 71L;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-29T03:00:00Z");

    @Mock private LesionPhotoRepository photoRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private MedicalRecordRepository recordRepository;
    @Mock private SkinLesionEpisodeRepository episodeRepository;
    @Mock private LesionLocationRepository locationRepository;
    @Mock private UserAccountRepository userAccountRepository;

    private LesionPhotoServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LesionPhotoServiceImpl(photoRepository, attachmentRepository, recordRepository,
                episodeRepository, locationRepository, new LesionOwnerCheck(userAccountRepository),
                Clock.fixed(Instant.from(NOW), ZoneOffset.ofHours(7)));
        logIn("benh_nhan");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void logIn(String role) {
        UserPrincipal principal = UserPrincipal.create(ACCOUNT_ID, "0912345678", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void givenCaller() {
        lenient().when(userAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(UserAccount.builder()
                .accountId(ACCOUNT_ID)
                .person(Person.builder().personId(PERSON_ID).build())
                .build()));
    }

    private Attachment givenAttachment(long ownerId, String mediaType) {
        Attachment attachment = Attachment.builder()
                .attachmentId(ATTACHMENT_ID)
                .medicalRecordId(RECORD_ID)
                .url("http://files.test/a.jpg")
                .mediaType(mediaType)
                .build();
        when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(attachment));
        when(recordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                MedicalRecord.builder().patientId(ownerId).build()));
        return attachment;
    }

    private void givenEpisode() {
        lenient().when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(SkinLesionEpisode.builder()
                .skinLesionEpisodeId(EPISODE_ID)
                .patientId(PERSON_ID)
                .build()));
    }

    private void givenLocation(long episodeId) {
        when(locationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(LesionLocation.builder()
                .lesionLocationId(LOCATION_ID)
                .skinLesionEpisodeId(episodeId)
                .build()));
    }

    private LesionPhoto photo(Long episodeId) {
        return LesionPhoto.builder()
                .photoId(PHOTO_ID)
                .attachmentId(ATTACHMENT_ID)
                .skinLesionEpisodeId(episodeId)
                .photographedAt(NOW.minusDays(1))
                .progressionMilestone("start")
                .itchNrsScore((short) 4)
                .imageUrl("http://a.test/1")
                .createdAt(NOW.minusDays(1))
                .updatedAt(NOW.minusDays(1))
                .attachment(Attachment.builder().url("http://files.test/a.jpg").build())
                .build();
    }

    private LesionPhoto givenPhoto() {
        LesionPhoto photo = photo(EPISODE_ID);
        when(photoRepository.findById(PHOTO_ID)).thenReturn(Optional.of(photo));
        return photo;
    }

    private void givenOwnedEpisodeAndImage() {
        givenCaller();
        givenAttachment(PERSON_ID, "IMAGE");
        givenEpisode();
    }

    private static CreateLesionPhotoRequest.CreateLesionPhotoRequestBuilder request() {
        return CreateLesionPhotoRequest.builder()
                .attachmentId(String.valueOf(ATTACHMENT_ID))
                .episodeId(String.valueOf(EPISODE_ID))
                .photographedAt(NOW.minusHours(1));
    }

    private static ErrorCode codeOf(Runnable call) {
        return assertThrows(AppException.class, call::run).getErrorCode();
    }

    private static DataIntegrityViolationException violation(String sqlState, String constraint) {
        SQLException sql = new SQLException("x", sqlState);
        return new DataIntegrityViolationException("x", new ConstraintViolationException("x", sql, constraint));
    }

    // One set of field values, sent through create and through edit: both share the same rules
    private record Fields(CreateLesionPhotoRequest create, UpdateLesionPhotoRequest update) {
    }

    private static Fields fields(String milestone, String itch, String pain, String burning,
                                 String wheal, String auas, String url) {
        return new Fields(
                request().progressionMilestone(milestone).itchNrsScore(number(itch)).painNrsScore(number(pain))
                        .burningNrsScore(number(burning)).whealCount(number(wheal)).localAuasIndex(number(auas))
                        .imageUrl(url).build(),
                UpdateLesionPhotoRequest.builder().progressionMilestone(milestone).itchNrsScore(number(itch))
                        .painNrsScore(number(pain)).burningNrsScore(number(burning)).whealCount(number(wheal))
                        .localAuasIndex(number(auas)).imageUrl(url).build());
    }

    private static BigDecimal number(String raw) {
        return raw == null ? null : new BigDecimal(raw);
    }

    private record Rejected(String name, ErrorCode code, String messagePart, Fields fields) {
        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<Rejected> rejectedFields() {
        ErrorCode range = ErrorCode.SYMPTOM_SCORE_OUT_OF_RANGE;
        ErrorCode bad = ErrorCode.INVALID_PARAMETER_VALUE;
        ErrorCode stage = ErrorCode.INVALID_MILESTONE_VALUE;
        return Stream.of(
                new Rejected("mốc viết hoa", stage, "Mốc tiến triển", fields("Peak", null, null, null, null, null, null)),
                new Rejected("ngứa 11", range, "diem_ngua_nrs", fields(null, "11", null, null, null, null, null)),
                new Rejected("ngứa 1e1000000", range, "diem_ngua_nrs",
                        fields(null, "1e1000000", null, null, null, null, null)),
                new Rejected("đau -1", range, "diem_dau_nrs", fields(null, null, "-1", null, null, null, null)),
                new Rejected("rát 10.5", range, "diem_bong_rat_nrs", fields(null, null, null, "10.5", null, null, null)),
                new Rejected("đau 3.5", bad, "diem_dau_nrs", fields(null, null, "3.5", null, null, null, null)),
                new Rejected("nốt sẩn âm", range, "wheal_count must not be negative",
                        fields(null, null, null, null, "-1", null, null)),
                new Rejected("nốt sẩn tràn int", bad, "wheal_count",
                        fields(null, null, null, null, "2147483648", null, null)),
                new Rejected("nốt sẩn số lẻ", bad, "wheal_count", fields(null, null, null, null, "1.5", null, null)),
                new Rejected("AUAS âm", bad, "local_auas_index", fields(null, null, null, null, null, "-0.01", null)),
                new Rejected("AUAS 1000", bad, "local_auas_index", fields(null, null, null, null, null, "1000", null)),
                new Rejected("AUAS 3 số lẻ", bad, "local_auas_index",
                        fields(null, null, null, null, null, "1.234", null)),
                new Rejected("url 501 ký tự", bad, "photo_url",
                        fields(null, null, null, null, null, null, "http://a.test/" + "a".repeat(487))),
                new Rejected("url không có host", bad, "photo_url",
                        fields(null, null, null, null, null, null, "http:///a.jpg")),
                new Rejected("url tương đối", bad, "photo_url", fields(null, null, null, null, null, null, "/a.jpg")),
                new Rejected("url ftp", bad, "photo_url", fields(null, null, null, null, null, null, "ftp://a.test/x")),
                new Rejected("url javascript", bad, "photo_url",
                        fields(null, null, null, null, null, null, "javascript:alert(1)")),
                new Rejected("url có khoảng trắng", bad, "photo_url",
                        fields(null, null, null, null, null, null, "http://a.test/a b")),
                new Rejected("mốc lỗi báo trước điểm lỗi", stage, "Mốc tiến triển",
                        fields("end", "12", null, null, null, null, null)),
                new Rejected("điểm lỗi báo trước nốt sẩn lỗi", range, "diem_ngua_nrs",
                        fields(null, "12", null, null, "1.5", null, null)),
                new Rejected("nốt sẩn lỗi báo trước AUAS lỗi", range, "wheal_count",
                        fields(null, null, null, null, "-1", "1000", null)),
                new Rejected("AUAS lỗi báo trước url lỗi", bad, "local_auas_index",
                        fields(null, null, null, null, null, "1000", "ftp://a")));
    }

    private static void assertRejected(Rejected expected, Runnable call) {
        AppException error = assertThrows(AppException.class, call::run);
        assertEquals(expected.code(), error.getErrorCode());
        assertTrue(error.getMessage().contains(expected.messagePart()), error.getMessage());
    }

    @Nested
    @DisplayName("LESION_CREATE_LESION_PHOTO")
    class Create {

        @Test
        @DisplayName("[Happy Path] Stores captured_at in UTC precision and returns the attachment URL")
        void createsPhoto() {
            givenOwnedEpisodeAndImage();
            when(photoRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

            LesionPhotoResponse response = service.createLesionPhoto(request()
                    .photographedAt(OffsetDateTime.parse("2026-11-29T09:00:00.123456789+07:00"))
                    .localAuasIndex(new BigDecimal("3.100"))
                    .itchNrsScore(new BigDecimal("-0"))
                    .progressionMilestone("  ")
                    .build());

            assertEquals(OffsetDateTime.parse("2026-11-29T02:00:00.123456Z"), response.getPhotographedAt());
            assertEquals(new BigDecimal("3.10"), response.getLocalAuasIndex());
            assertEquals((short) 0, response.getItchNrsScore());
            assertNull(response.getProgressionMilestone());
            assertEquals(NOW, response.getCreatedAt());
            assertEquals("http://files.test/a.jpg", response.getAttachment().getUrl());
        }

        @Test
        @DisplayName("[Alternate Path] Resolves episode_id from location_id when no episode is supplied")
        void fillsEpisodeFromLocation() {
            givenOwnedEpisodeAndImage();
            givenLocation(EPISODE_ID);
            when(photoRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

            LesionPhotoResponse response = service.createLesionPhoto(
                    request().episodeId("").locationId(String.valueOf(LOCATION_ID)).build());

            assertEquals(EPISODE_ID, response.getEpisodeId());
            assertEquals(LOCATION_ID, response.getLocationId());
        }

        @Test
        @DisplayName("[Unhappy Path] Validates required fields and parent ids in the specified order")
        void rejectsInOrder() {
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    codeOf(() -> service.createLesionPhoto(new CreateLesionPhotoRequest())));
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    codeOf(() -> service.createLesionPhoto(request().attachmentId("abc").photographedAt(null).build())));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    codeOf(() -> service.createLesionPhoto(request().attachmentId("99999999999999999999").build())));
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    codeOf(() -> service.createLesionPhoto(request().attachmentId("  ").build())));
            assertEquals(ErrorCode.PHOTO_NEEDS_EPISODE_OR_LOCATION,
                    codeOf(() -> service.createLesionPhoto(request().episodeId(" ").build())));
        }

        @Test
        @DisplayName("[Exception Path] Rejects missing, foreign, or non-image attachments")
        void checksAttachment() {
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND,
                    codeOf(() -> service.createLesionPhoto(request().build())));

            givenCaller();
            givenAttachment(PERSON_ID + 1, "IMAGE");
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    codeOf(() -> service.createLesionPhoto(request().build())));

            givenAttachment(PERSON_ID, "image");
            assertEquals(ErrorCode.IMAGE_FILE_REQUIRED,
                    codeOf(() -> service.createLesionPhoto(request().build())));
            verify(photoRepository, never()).saveAndFlush(any());
        }

        @ParameterizedTest(name = "{0} ra {1}")
        @CsvSource({
                "fk_anhtonthuong_tepdinhkem, ATTACHMENT_NOT_FOUND",
                "fk_anhtonthuong_dottonthuongda, LESION_EPISODE_NOT_FOUND",
                "fk_anhtonthuong_vitritonthuong, LESION_LOCATION_NOT_FOUND",
                "fk_anh_vitri_cung_dot, INVALID_PARAMETER_VALUE",
                ", INVALID_PARAMETER_VALUE",
        })
        @DisplayName("[Exception Path] Maps foreign-key violations by constraint name")
        void mapsForeignKeys(String constraint, ErrorCode expected) {
            givenOwnedEpisodeAndImage();
            when(photoRepository.saveAndFlush(any())).thenThrow(violation("23503", constraint));

            assertEquals(expected, codeOf(() -> service.createLesionPhoto(request().build())));
        }

        @Test
        @DisplayName("[Exception Path] Maps a database CHECK violation to 2003")
        void mapsCheckViolation() {
            givenOwnedEpisodeAndImage();
            when(photoRepository.saveAndFlush(any())).thenThrow(violation("23514", "ck_anh_so_luong"));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    codeOf(() -> service.createLesionPhoto(request().build())));
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects captured_at beyond the allowed future skew")
        void checksFutureWithClock() {
            givenOwnedEpisodeAndImage();
            when(photoRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, codeOf(() -> service.createLesionPhoto(
                    request().photographedAt(NOW.plusMinutes(5).plusSeconds(1)).build())));
            service.createLesionPhoto(request().photographedAt(NOW.plusMinutes(5)).build());
        }

        // covers: AC-4
        @ParameterizedTest(name = "{0}")
        @MethodSource("com.example.drmayday.features.lesion.service.impl.LesionPhotoServiceImplTest#rejectedFields")
        @DisplayName("[Unhappy Path] Rejects invalid fields with the expected code and field name without writing")
        void rejectsField(Rejected example) {
            givenOwnedEpisodeAndImage();

            assertRejected(example, () -> service.createLesionPhoto(example.fields().create()));
            verify(photoRepository, never()).saveAndFlush(any());
        }

        // covers: AC-1, AC-4
        @Test
        @DisplayName("[Happy Path] Persists every supplied field and accepts boundary values")
        void storesEveryField() {
            givenOwnedEpisodeAndImage();
            when(photoRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
            String longestUrl = "http://a.test/" + "a".repeat(486);

            LesionPhotoResponse response = service.createLesionPhoto(
                    fields(" peak ", "10", "3.0", "0", "2147483647", "999.99", "  " + longestUrl + "  ").create());

            ArgumentCaptor<LesionPhoto> saved = ArgumentCaptor.forClass(LesionPhoto.class);
            verify(photoRepository).saveAndFlush(saved.capture());
            LesionPhoto photo = saved.getValue();
            assertEquals(ATTACHMENT_ID, photo.getAttachmentId());
            assertEquals(EPISODE_ID, photo.getSkinLesionEpisodeId());
            assertNull(photo.getLesionLocationId());
            assertEquals(NOW.minusHours(1), photo.getPhotographedAt());
            assertEquals("peak", photo.getProgressionMilestone());
            assertEquals((short) 10, photo.getItchNrsScore());
            assertEquals((short) 3, photo.getPainNrsScore());
            assertEquals((short) 0, photo.getBurningNrsScore());
            assertEquals(Integer.MAX_VALUE, photo.getWhealCount());
            assertEquals(new BigDecimal("999.99"), photo.getLocalAuasIndex());
            assertEquals(longestUrl, photo.getImageUrl());
            assertEquals(NOW, photo.getCreatedAt());
            assertEquals(NOW, photo.getUpdatedAt());
            assertEquals(ATTACHMENT_ID, response.getAttachmentId());
            assertEquals(ATTACHMENT_ID, response.getAttachment().getAttachmentId());
            assertNull(response.getLocationId());
        }

        // covers: AC-4
        @ParameterizedTest
        @ValueSource(strings = {"start", "peak", "normal"})
        @DisplayName("[Alternate Path] Accepts every valid progression stage and uppercase HTTPS URLs")
        void acceptsMilestones(String milestone) {
            givenOwnedEpisodeAndImage();
            when(photoRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

            assertEquals(milestone, service.createLesionPhoto(
                    request().progressionMilestone(milestone).imageUrl("HTTPS://a.test/x").build())
                    .getProgressionMilestone());
        }

        // covers: AC-2
        @ParameterizedTest
        @ValueSource(strings = {"0", "-1", "abc", "1.5"})
        @DisplayName("[Unhappy Path] Rejects non-positive or malformed episode_id and location_id")
        void rejectsBadParentIds(String raw) {
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    codeOf(() -> service.createLesionPhoto(request().episodeId(raw).build())));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    codeOf(() -> service.createLesionPhoto(request().episodeId(null).locationId(raw).build())));
        }

        // covers: AC-2
        @Test
        @DisplayName("[Unhappy Path] Validates attachment, parent, and field errors in the specified order")
        void checksResourcesBeforeFields() {
            givenCaller();
            givenAttachment(PERSON_ID + 1, "IMAGE");
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    codeOf(() -> service.createLesionPhoto(request().progressionMilestone("end").build())));
            verify(episodeRepository, never()).findById(any());

            givenAttachment(PERSON_ID, "IMAGE");
            when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.LESION_EPISODE_NOT_FOUND,
                    codeOf(() -> service.createLesionPhoto(request().progressionMilestone("end").build())));
        }

        // covers: AC-8
        @Test
        @DisplayName("[Exception Path] Denies access when the attachment medical record is missing")
        void rejectsAttachmentWithoutRecord() {
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(
                    Attachment.builder().medicalRecordId(RECORD_ID).mediaType("IMAGE").build()));
            when(recordRepository.findById(RECORD_ID)).thenReturn(Optional.empty());

            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    codeOf(() -> service.createLesionPhoto(request().build())));
        }

        // covers: AC-9
        @Test
        @DisplayName("[Exception Path] Maps unrelated database write failures to 2003")
        void mapsOtherDataErrors() {
            givenOwnedEpisodeAndImage();
            when(photoRepository.saveAndFlush(any())).thenThrow(violation("22003", null));

            AppException error = assertThrows(AppException.class,
                    () -> service.createLesionPhoto(request().build()));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, error.getErrorCode());
            assertEquals("Dữ liệu ảnh tổn thương không hợp lệ", error.getMessage());
        }
    }

    @Nested
    @DisplayName("LESION_GET_LESION_PHOTOS")
    class GetList {

        @Test
        @DisplayName("[Happy Path] Allows a doctor to list photos by episode without ownership")
        void listsByEpisodeForDoctor() {
            logIn("bac_si");
            givenEpisode();
            when(photoRepository.findBySkinLesionEpisodeIdOrderByPhotographedAtAscPhotoIdAsc(EPISODE_ID))
                    .thenReturn(List.of(photo(EPISODE_ID)));

            assertEquals(1, service.getLesionPhotos(null, String.valueOf(EPISODE_ID)).size());
        }

        @Test
        @DisplayName("[Alternate Path] Allows the episode owner to list photos by location")
        void listsByLocationForOwner() {
            givenCaller();
            givenEpisode();
            givenLocation(EPISODE_ID);
            when(photoRepository.findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc(LOCATION_ID))
                    .thenReturn(List.of());

            assertEquals(0, service.getLesionPhotos(String.valueOf(LOCATION_ID), "").size());
        }

        @Test
        @DisplayName("[Exception Path] Rejects missing filters and a location outside the requested episode")
        void rejectsBadFilters() {
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, codeOf(() -> service.getLesionPhotos(null, " ")));

            givenEpisode();
            givenLocation(EPISODE_ID + 1);
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, codeOf(() -> service.getLesionPhotos(
                    String.valueOf(LOCATION_ID), String.valueOf(EPISODE_ID))));
        }

        // covers: AC-5
        @Test
        @DisplayName("[Alternate Path] Uses location filtering when an admin supplies both filters")
        void filtersByLocationWhenBothSent() {
            logIn("admin");
            givenEpisode();
            givenLocation(EPISODE_ID);
            LesionPhoto stored = photo(EPISODE_ID);
            stored.setLesionLocationId(LOCATION_ID);
            when(photoRepository.findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc(LOCATION_ID))
                    .thenReturn(List.of(stored));

            LesionPhotoResponse response = service.getLesionPhotos(
                    String.valueOf(LOCATION_ID), String.valueOf(EPISODE_ID)).get(0);

            assertEquals(PHOTO_ID, response.getPhotoId());
            assertEquals(LOCATION_ID, response.getLocationId());
            assertEquals("http://files.test/a.jpg", response.getAttachment().getUrl());
            verify(userAccountRepository, never()).findById(any());
        }

        // covers: AC-5
        @Test
        @DisplayName("[Exception Path] Returns the expected errors for missing parents and malformed ids")
        void rejectsMissingParents() {
            when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.empty());
            when(locationRepository.findById(LOCATION_ID)).thenReturn(Optional.empty());

            assertEquals(ErrorCode.LESION_EPISODE_NOT_FOUND,
                    codeOf(() -> service.getLesionPhotos(null, String.valueOf(EPISODE_ID))));
            assertEquals(ErrorCode.LESION_LOCATION_NOT_FOUND,
                    codeOf(() -> service.getLesionPhotos(String.valueOf(LOCATION_ID), null)));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, codeOf(() -> service.getLesionPhotos("abc", null)));
        }

        // covers: AC-5, AC-8
        @Test
        @DisplayName("[Exception Path] Denies a non-owner before querying photos")
        void rejectsOtherPatient() {
            givenCaller();
            when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(
                    SkinLesionEpisode.builder().patientId(PERSON_ID + 1).build()));

            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    codeOf(() -> service.getLesionPhotos(null, String.valueOf(EPISODE_ID))));
            verify(photoRepository, never()).findBySkinLesionEpisodeIdOrderByPhotographedAtAscPhotoIdAsc(any());
        }
    }

    @Nested
    @DisplayName("LESION_EDIT_LESION_PHOTO")
    class Edit {

        @Test
        @DisplayName("[Happy Path] Preserves null fields and clears text fields sent as blank")
        void mergesFields() {
            givenCaller();
            givenEpisode();
            LesionPhoto photo = givenPhoto();
            when(photoRepository.saveAndFlush(photo)).thenReturn(photo);

            LesionPhotoResponse response = service.editLesionPhoto(String.valueOf(PHOTO_ID),
                    UpdateLesionPhotoRequest.builder().progressionMilestone("").whealCount(BigDecimal.ONE).build());

            assertNull(response.getProgressionMilestone());
            assertEquals(1, response.getWhealCount());
            assertEquals((short) 4, response.getItchNrsScore());
            assertEquals("http://a.test/1", response.getImageUrl());
            assertEquals(NOW, photo.getUpdatedAt());
        }

        @Test
        @DisplayName("[Alternate Path] Performs no database write when no fields are supplied")
        void skipsEmptyUpdate() {
            givenCaller();
            givenEpisode();
            givenPhoto();

            service.editLesionPhoto(String.valueOf(PHOTO_ID), new UpdateLesionPhotoRequest());

            verify(photoRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Leaves every field unchanged when one supplied field is invalid")
        void leavesEntityUntouchedOnError() {
            givenCaller();
            givenEpisode();
            LesionPhoto photo = givenPhoto();

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, codeOf(() -> service.editLesionPhoto(
                    String.valueOf(PHOTO_ID), UpdateLesionPhotoRequest.builder()
                            .progressionMilestone("peak").imageUrl("ftp://a.test").build())));
            assertEquals("start", photo.getProgressionMilestone());
        }

        @Test
        @DisplayName("[Exception Path] Returns 7003 for a missing photo and denies photos without an episode")
        void handlesMissingAndConcurrentDelete() {
            when(photoRepository.findById(PHOTO_ID)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.LESION_PHOTO_NOT_FOUND, codeOf(() -> service.editLesionPhoto(
                    String.valueOf(PHOTO_ID), new UpdateLesionPhotoRequest())));

            when(photoRepository.findById(PHOTO_ID)).thenReturn(Optional.of(photo(null)));
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, codeOf(() -> service.editLesionPhoto(
                    String.valueOf(PHOTO_ID), new UpdateLesionPhotoRequest())));

            givenCaller();
            givenEpisode();
            givenPhoto();
            when(photoRepository.saveAndFlush(any()))
                    .thenThrow(new ObjectOptimisticLockingFailureException(LesionPhoto.class, PHOTO_ID));
            assertEquals(ErrorCode.LESION_PHOTO_NOT_FOUND, codeOf(() -> service.editLesionPhoto(
                    String.valueOf(PHOTO_ID), UpdateLesionPhotoRequest.builder().whealCount(BigDecimal.ONE).build())));
        }

        // covers: AC-4, AC-6
        @ParameterizedTest(name = "{0}")
        @MethodSource("com.example.drmayday.features.lesion.service.impl.LesionPhotoServiceImplTest#rejectedFields")
        @DisplayName("[Unhappy Path] Applies create-time validation rules to updates without writing")
        void rejectsField(Rejected example) {
            givenCaller();
            givenEpisode();
            givenPhoto();

            assertRejected(example,
                    () -> service.editLesionPhoto(String.valueOf(PHOTO_ID), example.fields().update()));
            verify(photoRepository, never()).saveAndFlush(any());
        }

        // covers: AC-6
        @Test
        @DisplayName("[Happy Path] Persists every supplied field without changing attachment or episode links")
        void updatesEveryField() {
            givenCaller();
            givenEpisode();
            LesionPhoto photo = givenPhoto();
            when(photoRepository.saveAndFlush(photo)).thenReturn(photo);
            UpdateLesionPhotoRequest update =
                    fields("normal", "1", "2", "3", "5", "6.5", "https://a.test/2").update();
            update.setPhotographedAt(OffsetDateTime.parse("2026-11-20T09:00:00.123456789+07:00"));

            service.editLesionPhoto(String.valueOf(PHOTO_ID), update);

            assertEquals(OffsetDateTime.parse("2026-11-20T02:00:00.123456Z"), photo.getPhotographedAt());
            assertEquals("normal", photo.getProgressionMilestone());
            assertEquals((short) 1, photo.getItchNrsScore());
            assertEquals((short) 2, photo.getPainNrsScore());
            assertEquals((short) 3, photo.getBurningNrsScore());
            assertEquals(5, photo.getWhealCount());
            assertEquals(new BigDecimal("6.50"), photo.getLocalAuasIndex());
            assertEquals("https://a.test/2", photo.getImageUrl());
            assertEquals(ATTACHMENT_ID, photo.getAttachmentId());
            assertEquals(EPISODE_ID, photo.getSkinLesionEpisodeId());
            assertEquals(NOW.minusDays(1), photo.getCreatedAt());
            assertEquals(NOW, photo.getUpdatedAt());
        }

        // covers: AC-6
        @Test
        @DisplayName("[Alternate Path] Clears progression_stage and photo_url when sent as whitespace")
        void clearsBlankText() {
            givenCaller();
            givenEpisode();
            LesionPhoto photo = givenPhoto();
            when(photoRepository.saveAndFlush(photo)).thenReturn(photo);

            service.editLesionPhoto(String.valueOf(PHOTO_ID),
                    UpdateLesionPhotoRequest.builder().progressionMilestone("  ").imageUrl("  ").build());

            assertNull(photo.getProgressionMilestone());
            assertNull(photo.getImageUrl());
            assertEquals(NOW.minusDays(1), photo.getPhotographedAt());
        }

        // covers: AC-4, AC-6
        @Test
        @DisplayName("[Unhappy Path] Rejects captured_at values in the future")
        void rejectsFutureTime() {
            givenCaller();
            givenEpisode();
            givenPhoto();

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, codeOf(() -> service.editLesionPhoto(
                    String.valueOf(PHOTO_ID),
                    UpdateLesionPhotoRequest.builder().photographedAt(NOW.plusMinutes(6)).build())));
        }

        // covers: AC-6
        @Test
        @DisplayName("[Unhappy Path] Returns 2001 for a blank id and 2003 for a non-positive id")
        void rejectsBadId() {
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    codeOf(() -> service.editLesionPhoto(" ", new UpdateLesionPhotoRequest())));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    codeOf(() -> service.editLesionPhoto("0", new UpdateLesionPhotoRequest())));
        }

        // covers: AC-6, AC-8
        @Test
        @DisplayName("[Exception Path] Checks ownership before fields and denies photos with missing episodes")
        void checksOwnerBeforeFields() {
            givenCaller();
            givenPhoto();
            UpdateLesionPhotoRequest invalid = UpdateLesionPhotoRequest.builder().progressionMilestone("end").build();

            when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(
                    SkinLesionEpisode.builder().patientId(PERSON_ID + 1).build()));
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    codeOf(() -> service.editLesionPhoto(String.valueOf(PHOTO_ID), invalid)));

            when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    codeOf(() -> service.editLesionPhoto(String.valueOf(PHOTO_ID), invalid)));
            verify(photoRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("LESION_DELETE_LESION_PHOTO")
    class Delete {

        @Test
        @DisplayName("[Happy Path] Deletes photo metadata without deleting the attachment")
        void deletesPhotoOnly() {
            givenCaller();
            givenEpisode();
            LesionPhoto photo = givenPhoto();

            service.deleteLesionPhoto(String.valueOf(PHOTO_ID));

            verify(photoRepository).delete(photo);
            verify(photoRepository).flush();
            verify(attachmentRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Exception Path] Returns 7003 when a concurrent delete wins")
        void mapsConcurrentDelete() {
            givenCaller();
            givenEpisode();
            givenPhoto();
            doThrow(new ObjectOptimisticLockingFailureException(LesionPhoto.class, PHOTO_ID))
                    .when(photoRepository).flush();

            assertEquals(ErrorCode.LESION_PHOTO_NOT_FOUND,
                    codeOf(() -> service.deleteLesionPhoto(String.valueOf(PHOTO_ID))));
        }

        // covers: AC-7
        @Test
        @DisplayName("[Unhappy Path] Returns 2001 for a blank id, 2003 for an invalid id, and 7003 when absent")
        void rejectsBadId() {
            when(photoRepository.findById(PHOTO_ID)).thenReturn(Optional.empty());

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, codeOf(() -> service.deleteLesionPhoto(null)));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, codeOf(() -> service.deleteLesionPhoto("abc")));
            assertEquals(ErrorCode.LESION_PHOTO_NOT_FOUND,
                    codeOf(() -> service.deleteLesionPhoto(String.valueOf(PHOTO_ID))));
        }

        // covers: AC-7, AC-8
        @Test
        @DisplayName("[Exception Path] Denies a foreign owner without deleting the photo")
        void rejectsOtherPatient() {
            givenCaller();
            givenPhoto();
            when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(
                    SkinLesionEpisode.builder().patientId(PERSON_ID + 1).build()));

            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    codeOf(() -> service.deleteLesionPhoto(String.valueOf(PHOTO_ID))));
            verify(photoRepository, never()).delete(any());
        }
    }
}
