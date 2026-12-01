package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.LesionLocation;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.lesion.dto.CreateLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.LesionLocationResponse;
import com.example.drmayday.features.lesion.dto.UpdateLesionLocationRequest;
import com.example.drmayday.repository.LesionLocationRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.SkinLesionEpisodeRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LesionLocationServiceImplTest {

    // The account id and the person id differ on purpose: mixing them up must fail a test
    private static final long ACCOUNT_ID = 50L;
    private static final long PERSON_ID = 7L;
    private static final long EPISODE_ID = 11L;
    private static final long LOCATION_ID = 31L;

    @Mock private LesionLocationRepository locationRepository;
    @Mock private SkinLesionEpisodeRepository episodeRepository;
    @Mock private LesionPhotoRepository photoRepository;
    @Mock private UserAccountRepository userAccountRepository;

    private LesionLocationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LesionLocationServiceImpl(locationRepository, episodeRepository, photoRepository,
                new LesionOwnerCheck(userAccountRepository));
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

    private void givenCaller(long personId) {
        when(userAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(UserAccount.builder()
                .accountId(ACCOUNT_ID)
                .person(Person.builder().personId(personId).build())
                .build()));
    }

    private void givenEpisode() {
        when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(SkinLesionEpisode.builder()
                .skinLesionEpisodeId(EPISODE_ID)
                .patientId(PERSON_ID)
                .build()));
    }

    private LesionLocation givenLocation() {
        LesionLocation location = LesionLocation.builder()
                .lesionLocationId(LOCATION_ID)
                .skinLesionEpisodeId(EPISODE_ID)
                .bodyLocation("Canh tay")
                .relatedMedicationName("Aspirin")
                .onsetContext("Khac")
                .otherOnsetContext("Stress")
                .durationUnit("hour")
                .createdAt(OffsetDateTime.parse("2026-11-01T00:00:00Z"))
                .updatedAt(OffsetDateTime.parse("2026-11-01T00:00:00Z"))
                .build();
        when(locationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(location));
        return location;
    }

    private void givenOwnedLocation() {
        givenLocation();
        givenEpisode();
        givenCaller(PERSON_ID);
    }

    private void givenOwnedEpisode() {
        givenEpisode();
        givenCaller(PERSON_ID);
    }

    private void givenSaveSucceeds() {
        when(locationRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            LesionLocation saved = invocation.getArgument(0);
            saved.setLesionLocationId(LOCATION_ID);
            return saved;
        });
    }

    private static CreateLesionLocationRequest.CreateLesionLocationRequestBuilder validCreate() {
        return CreateLesionLocationRequest.builder()
                .episodeId(String.valueOf(EPISODE_ID))
                .bodyLocation("Canh tay");
    }

    private static DataIntegrityViolationException sqlError(String sqlState) {
        return new DataIntegrityViolationException("x", new SQLException("x", sqlState));
    }

    private static void assertCode(ErrorCode expected, Runnable call) {
        assertEquals(expected, assertThrows(AppException.class, call::run).getErrorCode());
    }

    @Nested
    @DisplayName("createLesionLocation")
    class Create {

        @Test
        @DisplayName("[Happy Path] Trim, chuẩn hóa Khác thành Khac, đơn vị chữ thường, chuỗi rỗng thành NULL")
        void createsNormalizedLocation() {
            givenOwnedEpisode();
            givenSaveSucceeds();

            LesionLocationResponse response = service.createLesionLocation(validCreate()
                    .episodeId("  11  ")
                    .bodyLocation("  Canh tay  ")
                    .relatedMedicationName("   ")
                    .onsetContext(" KHÁC ")
                    .otherOnsetContext(" Stress ")
                    .durationUnit("HOUR")
                    .build());

            assertEquals(String.valueOf(LOCATION_ID), response.getLocationId());
            assertEquals(String.valueOf(EPISODE_ID), response.getEpisodeId());
            assertEquals("Canh tay", response.getBodyLocation());
            assertNull(response.getRelatedMedicationName());
            assertEquals("Khac", response.getOnsetContext());
            assertEquals("Stress", response.getOtherOnsetContext());
            assertEquals("hour", response.getDurationUnit());
        }

        @Test
        @DisplayName("[Happy Path] Thời điểm tạo theo UTC, làm tròn xuống micro giây như cột TIMESTAMPTZ")
        void setsCreatedAtAsStored() {
            givenOwnedEpisode();
            givenSaveSucceeds();

            LesionLocationResponse response = service.createLesionLocation(validCreate().build());

            ArgumentCaptor<LesionLocation> saved = ArgumentCaptor.forClass(LesionLocation.class);
            verify(locationRepository).saveAndFlush(saved.capture());
            OffsetDateTime createdAt = saved.getValue().getCreatedAt();
            assertEquals(ZoneOffset.UTC, createdAt.getOffset());
            assertEquals(0, createdAt.getNano() % 1_000);
            assertEquals(createdAt, saved.getValue().getUpdatedAt());
            assertEquals(createdAt, response.getCreatedAt());
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        @DisplayName("[Unhappy Path] Thiếu episode_id trả 2001")
        void rejectsBlankEpisodeId(String episodeId) {
            assertCode(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createLesionLocation(validCreate().episodeId(episodeId).build()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"abc", "0", "-1", "99999999999999999999"})
        @DisplayName("[Unhappy Path] episode_id không phải số nguyên dương trả 2003")
        void rejectsInvalidEpisodeId(String episodeId) {
            assertCode(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createLesionLocation(validCreate().episodeId(episodeId).build()));
        }

        @Test
        @DisplayName("[Exception Path] Đợt không có trả 7001")
        void rejectsMissingEpisode() {
            assertCode(ErrorCode.LESION_EPISODE_NOT_FOUND,
                    () -> service.createLesionLocation(validCreate().build()));
        }

        @Test
        @DisplayName("[Exception Path] Đợt của người khác trả 3106, kiểm trước vi_tri_co_the")
        void rejectsForeignEpisode() {
            givenEpisode();
            givenCaller(999L);

            assertCode(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.createLesionLocation(validCreate().bodyLocation(" ").build()));
        }

        @Test
        @DisplayName("[Exception Path] Không có UserAccount trả 3106, không rơi về account id")
        void rejectsMissingAccount() {
            when(episodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(ACCOUNT_ID)
                    .build()));

            assertCode(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.createLesionLocation(validCreate().build()));
        }

        @Test
        @DisplayName("[Exception Path] Tài khoản không có Person trả 3106")
        void rejectsAccountWithoutPerson() {
            givenEpisode();
            when(userAccountRepository.findById(ACCOUNT_ID))
                    .thenReturn(Optional.of(UserAccount.builder().accountId(ACCOUNT_ID).build()));

            assertCode(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.createLesionLocation(validCreate().build()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        @DisplayName("[Unhappy Path] vi_tri_co_the rỗng trả 7005")
        void rejectsBlankBodyLocation(String bodyLocation) {
            givenOwnedEpisode();

            assertCode(ErrorCode.BODY_PART_CANNOT_BE_EMPTY,
                    () -> service.createLesionLocation(validCreate().bodyLocation(bodyLocation).build()));
        }

        @ParameterizedTest
        @CsvSource({
                "256,1,1,1",
                "1,256,1,1",
                "1,1,101,1",
                "1,1,1,256"
        })
        @DisplayName("[Unhappy Path] Chuỗi vượt độ dài cột trả 2003")
        void rejectsTooLongText(int body, int medication, int duration, int context) {
            givenOwnedEpisode();
            CreateLesionLocationRequest request = validCreate()
                    .bodyLocation("a".repeat(body))
                    .relatedMedicationName("a".repeat(medication))
                    .medicationUseDurationBeforeOnset("a".repeat(duration))
                    .onsetContext("a".repeat(context))
                    .build();

            assertCode(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createLesionLocation(request));
        }

        @ParameterizedTest
        @CsvSource(value = {
                "Khac,NULL,NULL",
                "Khác,'  ',NULL",
                "An uong,Chi tiet,NULL",
                "NULL,Chi tiet,NULL",
                "NULL,NULL,week"
        }, nullValues = "NULL")
        @DisplayName("[Unhappy Path] Cặp hoàn cảnh sai hoặc đơn vị lạ trả 2003")
        void rejectsInvalidContextOrUnit(String context, String other, String unit) {
            givenOwnedEpisode();
            CreateLesionLocationRequest request = validCreate()
                    .onsetContext(context)
                    .otherOnsetContext(other)
                    .durationUnit(unit)
                    .build();

            assertCode(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createLesionLocation(request));
            verify(locationRepository, never()).saveAndFlush(any());
        }

        @ParameterizedTest
        @CsvSource({
                "23503,LESION_EPISODE_NOT_FOUND",
                "23514,INVALID_PARAMETER_VALUE",
                "22021,INVALID_PARAMETER_VALUE"
        })
        @DisplayName("[Exception Path] Lỗi database đổi thành mã rõ ràng, không phải 9999")
        void translatesDatabaseErrors(String sqlState, ErrorCode expected) {
            givenOwnedEpisode();
            when(locationRepository.saveAndFlush(any())).thenThrow(sqlError(sqlState));

            assertCode(expected, () -> service.createLesionLocation(validCreate().build()));
        }

        // covers: AC-3
        @Test
        @DisplayName("[Alternate Path] Chuỗi dài đúng bằng giới hạn cột, đo sau khi trim, được chấp nhận")
        void acceptsTextAtColumnLimit() {
            givenOwnedEpisode();
            givenSaveSucceeds();

            LesionLocationResponse response = service.createLesionLocation(validCreate()
                    .bodyLocation("  " + "a".repeat(255) + "  ")
                    .relatedMedicationName("b".repeat(255))
                    .medicationUseDurationBeforeOnset("c".repeat(100))
                    .onsetContext("d".repeat(255))
                    .build());

            assertEquals(255, response.getBodyLocation().length());
            assertEquals(255, response.getRelatedMedicationName().length());
            assertEquals(100, response.getMedicationUseDurationBeforeOnset().length());
            assertEquals(255, response.getOnsetContext().length());
        }

        // covers: AC-3
        @Test
        @DisplayName("[Alternate Path] Trường không bắt buộc chỉ có khoảng trắng được lưu là NULL")
        void storesBlankOptionalFieldsAsNull() {
            givenOwnedEpisode();
            givenSaveSucceeds();

            LesionLocationResponse response = service.createLesionLocation(validCreate()
                    .relatedMedicationName(" ")
                    .medicationUseDurationBeforeOnset(" ")
                    .onsetContext(" ")
                    .otherOnsetContext(" ")
                    .durationUnit(" ")
                    .build());

            assertNull(response.getRelatedMedicationName());
            assertNull(response.getMedicationUseDurationBeforeOnset());
            assertNull(response.getOnsetContext());
            assertNull(response.getOtherOnsetContext());
            assertNull(response.getDurationUnit());
        }
    }

    @Nested
    @DisplayName("getLesionLocations")
    class GetList {

        @Test
        @DisplayName("[Happy Path] Chủ đợt nhận danh sách theo thứ tự của repository")
        void listsForOwner() {
            givenOwnedEpisode();
            when(locationRepository.findByEpisodeOrdered(EPISODE_ID)).thenReturn(List.of(
                    LesionLocation.builder().lesionLocationId(2L).skinLesionEpisodeId(EPISODE_ID).build(),
                    LesionLocation.builder().lesionLocationId(1L).skinLesionEpisodeId(EPISODE_ID).build()));

            List<LesionLocationResponse> result = service.getLesionLocations("11");

            assertEquals(List.of("2", "1"), result.stream().map(LesionLocationResponse::getLocationId).toList());
        }

        @ParameterizedTest
        @ValueSource(strings = {"bac_si", "admin"})
        @DisplayName("[Alternate Path] Bác sĩ và admin xem mọi đợt, không cần UserAccount")
        void listsForStaff(String role) {
            logIn(role);
            givenEpisode();
            when(locationRepository.findByEpisodeOrdered(EPISODE_ID)).thenReturn(List.of());

            assertEquals(List.of(), service.getLesionLocations("11"));
            verify(userAccountRepository, never()).findById(any());
        }

        // covers: AC-4
        @Test
        @DisplayName("[Unhappy Path] episode_id sai dạng trả 2003, bác sĩ hỏi đợt không có vẫn nhận 7001")
        void rejectsInvalidIdAndMissingEpisodeForStaff() {
            assertCode(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.getLesionLocations("abc"));

            logIn("bac_si");
            assertCode(ErrorCode.LESION_EPISODE_NOT_FOUND, () -> service.getLesionLocations("11"));
        }

        @Test
        @DisplayName("[Exception Path] Bệnh nhân khác trả 3106")
        void rejectsForeignPatient() {
            givenEpisode();
            givenCaller(999L);

            assertCode(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getLesionLocations("11"));
        }

        @Test
        @DisplayName("[Unhappy Path] episode_id thiếu trả 2001, đợt không có trả 7001")
        void rejectsBadEpisode() {
            assertCode(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.getLesionLocations(null));
            assertCode(ErrorCode.LESION_EPISODE_NOT_FOUND, () -> service.getLesionLocations("11"));
        }
    }

    @Nested
    @DisplayName("editLesionLocation")
    class Edit {

        private LesionLocationResponse edit(UpdateLesionLocationRequest request) {
            return service.editLesionLocation(String.valueOf(LOCATION_ID), request);
        }

        @Test
        @DisplayName("[Happy Path] Trường null giữ nguyên, chuỗi rỗng xóa trường chữ")
        void keepsNullAndClearsBlank() {
            givenOwnedLocation();
            givenSaveSucceeds();

            LesionLocationResponse response = edit(UpdateLesionLocationRequest.builder()
                    .relatedMedicationName("")
                    .build());

            assertNull(response.getRelatedMedicationName());
            assertEquals("Canh tay", response.getBodyLocation());
            assertEquals("Khac", response.getOnsetContext());
            assertEquals("Stress", response.getOtherOnsetContext());
            assertEquals("hour", response.getDurationUnit());
        }

        @ParameterizedTest
        @CsvSource(value = {
                "NULL,Thieu ngu,Khac,Thieu ngu",
                "An uong,NULL,An uong,NULL",
                "'',NULL,NULL,NULL",
                "Khác,NULL,Khac,Stress"
        }, nullValues = "NULL")
        @DisplayName("[Alternate Path] Ghép hoàn cảnh gửi lên với giá trị đang lưu")
        void mergesOnsetContext(String context, String other, String expectedContext, String expectedOther) {
            givenOwnedLocation();
            givenSaveSucceeds();

            LesionLocationResponse response = edit(UpdateLesionLocationRequest.builder()
                    .onsetContext(context)
                    .otherOnsetContext(other)
                    .build());

            assertEquals(expectedContext, response.getOnsetContext());
            assertEquals(expectedOther, response.getOtherOnsetContext());
        }

        @Test
        @DisplayName("[Alternate Path] Không gửi trường nào thì không ghi database")
        void skipsWriteWhenEmpty() {
            givenOwnedLocation();

            LesionLocationResponse response = edit(new UpdateLesionLocationRequest());

            assertEquals("Canh tay", response.getBodyLocation());
            verify(locationRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] vi_tri_co_the gửi rỗng trả 7005")
        void rejectsBlankBodyLocation() {
            givenOwnedLocation();

            assertCode(ErrorCode.BODY_PART_CANNOT_BE_EMPTY,
                    () -> edit(UpdateLesionLocationRequest.builder().bodyLocation(" ").build()));
        }

        @Test
        @DisplayName("[Unhappy Path] id rỗng trả 2001, sai dạng trả 2003, không có trả 7002")
        void rejectsBadId() {
            UpdateLesionLocationRequest request = new UpdateLesionLocationRequest();

            assertCode(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.editLesionLocation(" ", request));
            assertCode(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.editLesionLocation("abc", request));
            assertCode(ErrorCode.LESION_LOCATION_NOT_FOUND, () -> service.editLesionLocation("31", request));
        }

        @Test
        @DisplayName("[Exception Path] Vị trí của người khác trả 3106 dù body rỗng")
        void rejectsForeignLocation() {
            givenLocation();
            givenEpisode();
            givenCaller(999L);

            assertCode(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> edit(new UpdateLesionLocationRequest()));
        }

        // covers: AC-3, AC-5
        @Test
        @DisplayName("[Happy Path] Cập nhật từng trường theo giá trị gửi lên, đã trim và chuẩn hóa")
        void updatesEverySentField() {
            givenOwnedLocation();
            givenSaveSucceeds();
            OffsetDateTime onset = OffsetDateTime.parse("2026-11-20T10:00:00+07:00");

            LesionLocationResponse response = edit(UpdateLesionLocationRequest.builder()
                    .bodyLocation("  Lung  ")
                    .onsetAt(onset)
                    .relatedMedicationName(" Cetirizine ")
                    .medicationUseDurationBeforeOnset(" 3 ")
                    .durationUnit("DAY")
                    .build());

            assertEquals("Lung", response.getBodyLocation());
            assertEquals(onset, response.getOnsetAt());
            assertEquals("Cetirizine", response.getRelatedMedicationName());
            assertEquals("3", response.getMedicationUseDurationBeforeOnset());
            assertEquals("day", response.getDurationUnit());
        }

        // covers: AC-5
        @Test
        @DisplayName("[Alternate Path] Gửi lại đúng giá trị cũ vẫn ghi và đổi thời điểm cập nhật, giữ thời điểm tạo")
        void writesWhenValueUnchanged() {
            LesionLocation location = givenLocation();
            givenEpisode();
            givenCaller(PERSON_ID);
            givenSaveSucceeds();
            OffsetDateTime createdAt = location.getCreatedAt();

            edit(UpdateLesionLocationRequest.builder().bodyLocation("Canh tay").build());

            verify(locationRepository).saveAndFlush(location);
            assertTrue(location.getUpdatedAt().isAfter(createdAt));
            assertEquals(createdAt, location.getCreatedAt());
        }

        // covers: AC-3, AC-5
        @ParameterizedTest
        @CsvSource(value = {
                "NULL,'',NULL",
                "An uong,Chi tiet,NULL",
                "NULL,NULL,week"
        }, nullValues = "NULL")
        @DisplayName("[Unhappy Path] Cặp hoàn cảnh đích sai hoặc đơn vị lạ trả 2003 và không ghi")
        void rejectsInvalidContextOrUnit(String context, String other, String unit) {
            givenOwnedLocation();
            UpdateLesionLocationRequest request = UpdateLesionLocationRequest.builder()
                    .onsetContext(context)
                    .otherOnsetContext(other)
                    .durationUnit(unit)
                    .build();

            assertCode(ErrorCode.INVALID_PARAMETER_VALUE, () -> edit(request));
            verify(locationRepository, never()).saveAndFlush(any());
        }

        // covers: AC-3, AC-5
        @Test
        @DisplayName("[Unhappy Path] Gửi _khac khi hoàn cảnh đang lưu không phải Khac trả 2003")
        void rejectsDetailWhenStoredContextIsNotOther() {
            LesionLocation location = givenLocation();
            location.setOnsetContext("An uong");
            location.setOtherOnsetContext(null);
            givenEpisode();
            givenCaller(PERSON_ID);

            assertCode(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> edit(UpdateLesionLocationRequest.builder().otherOnsetContext("Chi tiet").build()));
        }

        // covers: AC-3
        @ParameterizedTest
        @CsvSource({
                "256,1,1",
                "1,256,1",
                "1,1,101"
        })
        @DisplayName("[Unhappy Path] Sửa với chuỗi vượt độ dài cột trả 2003")
        void rejectsTooLongText(int body, int medication, int duration) {
            givenOwnedLocation();
            UpdateLesionLocationRequest request = UpdateLesionLocationRequest.builder()
                    .bodyLocation("a".repeat(body))
                    .relatedMedicationName("a".repeat(medication))
                    .medicationUseDurationBeforeOnset("a".repeat(duration))
                    .build();

            assertCode(ErrorCode.INVALID_PARAMETER_VALUE, () -> edit(request));
        }

        // covers: AC-5
        @Test
        @DisplayName("[Exception Path] Kiểm chủ sở hữu trước các trường: vị trí người khác trả 3106, không phải 7005")
        void checksOwnerBeforeFields() {
            givenLocation();
            givenEpisode();
            givenCaller(999L);

            assertCode(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> edit(UpdateLesionLocationRequest.builder().bodyLocation(" ").build()));
        }

        // covers: AC-3
        @Test
        @DisplayName("[Exception Path] Database từ chối vì CHECK khi sửa trả 2003")
        void translatesCheckViolation() {
            givenOwnedLocation();
            when(locationRepository.saveAndFlush(any())).thenThrow(sqlError("23514"));

            assertCode(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> edit(UpdateLesionLocationRequest.builder().durationUnit("day").build()));
        }

        @Test
        @DisplayName("[Exception Path] Vị trí bị xóa song song trả 7002")
        void translatesConcurrentDelete() {
            givenOwnedLocation();
            when(locationRepository.saveAndFlush(any()))
                    .thenThrow(new ObjectOptimisticLockingFailureException(LesionLocation.class, LOCATION_ID));

            assertCode(ErrorCode.LESION_LOCATION_NOT_FOUND,
                    () -> edit(UpdateLesionLocationRequest.builder().durationUnit("day").build()));
        }
    }

    @Nested
    @DisplayName("deleteLesionLocation")
    class Delete {

        private void delete() {
            service.deleteLesionLocation(String.valueOf(LOCATION_ID));
        }

        @Test
        @DisplayName("[Happy Path] Xóa vị trí không có ảnh")
        void deletesLocation() {
            givenOwnedLocation();

            delete();

            verify(locationRepository).delete(any());
            verify(locationRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Vị trí còn ảnh trả 7009 với thông báo về vị trí")
        void rejectsLocationWithPhotos() {
            givenOwnedLocation();
            when(photoRepository.existsByLesionLocationId(LOCATION_ID)).thenReturn(true);

            AppException ex = assertThrows(AppException.class, this::delete);

            assertEquals(ErrorCode.EPISODE_HAS_CHILD_DATA, ex.getErrorCode());
            assertEquals("Vị trí tổn thương vẫn còn ảnh đính kèm", ex.getMessage());
            verify(locationRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Exception Path] Ảnh gắn vào đúng lúc xóa (23503) trả 7009")
        void translatesForeignKeyViolation() {
            givenOwnedLocation();
            org.mockito.Mockito.doThrow(sqlError("23503")).when(locationRepository).flush();

            assertCode(ErrorCode.EPISODE_HAS_CHILD_DATA, this::delete);
        }

        @Test
        @DisplayName("[Exception Path] Xóa song song, lệnh thua nhận 7002")
        void translatesConcurrentDelete() {
            givenOwnedLocation();
            org.mockito.Mockito.doThrow(new ObjectOptimisticLockingFailureException(LesionLocation.class, LOCATION_ID))
                    .when(locationRepository).flush();

            assertCode(ErrorCode.LESION_LOCATION_NOT_FOUND, this::delete);
        }

        // covers: AC-6
        @Test
        @DisplayName("[Unhappy Path] id rỗng trả 2001, sai dạng trả 2003")
        void rejectsBadId() {
            assertCode(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.deleteLesionLocation(" "));
            assertCode(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.deleteLesionLocation("abc"));
        }

        // covers: AC-6
        @Test
        @DisplayName("[Exception Path] Lỗi database không phải khóa ngoại được ném tiếp, không đổi thành 7009")
        void rethrowsOtherDatabaseErrors() {
            givenOwnedLocation();
            DataIntegrityViolationException error = sqlError("23514");
            org.mockito.Mockito.doThrow(error).when(locationRepository).flush();

            assertSame(error, assertThrows(DataIntegrityViolationException.class, this::delete));
        }

        @Test
        @DisplayName("[Exception Path] Vị trí không có trả 7002, của người khác trả 3106")
        void rejectsMissingOrForeign() {
            assertCode(ErrorCode.LESION_LOCATION_NOT_FOUND, this::delete);

            givenLocation();
            givenEpisode();
            givenCaller(999L);
            assertCode(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, this::delete);
        }
    }
}
