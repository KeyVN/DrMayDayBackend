package com.example.drmayday.features.lesion.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.Attachment;
import com.example.drmayday.entity.LesionLocation;
import com.example.drmayday.entity.LesionPhoto;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionEpisodeResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionLocationResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPageResponse;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoRequest;
import com.example.drmayday.features.lesion.dto.SlideLesionPhotoResponse;
import com.example.drmayday.features.lesion.service.impl.SlideLesionTrackingServiceImpl;
import com.example.drmayday.features.media.service.StorageService;
import com.example.drmayday.repository.AttachmentRepository;
import com.example.drmayday.repository.LesionLocationRepository;
import com.example.drmayday.repository.LesionPhotoRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.SkinLesionEpisodeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlideLesionTrackingServiceImplTest {

    private static final long PATIENT_USER_ID = 50L;
    private static final long PATIENT_PERSON_ID = 2L;
    private static final long OTHER_PATIENT_PERSON_ID = 99L;
    private static final long DOCTOR_USER_ID = 30L;
    private static final long DOCTOR_PERSON_ID = 12L;
    private static final long RECORD_CAP_ID = 101L;
    private static final long RECORD_MAN_ID = 102L;
    private static final long EPISODE_ID = 201L;

    @Mock
    private SkinLesionEpisodeRepository skinLesionEpisodeRepository;

    @Mock
    private LesionLocationRepository lesionLocationRepository;

    @Mock
    private LesionPhotoRepository lesionPhotoRepository;

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private SlideLesionTrackingServiceImpl service;

    @BeforeEach
    void setUp() {
        authenticateAs(PATIENT_USER_ID, PATIENT_PERSON_ID, "benh_nhan");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Long userId, Long personId, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, "0912345678", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static MedicalRecord record(Long id, Long patientId, String type, String status) {
        return MedicalRecord.builder()
                .medicalRecordId(id)
                .patientId(patientId)
                .medicalRecordType(type)
                .status(status)
                .build();
    }

    private static void assertError(ErrorCode expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("Tier 1 - Lesion Episodes")
    class EpisodeTests {

        @Test
        @DisplayName("Creates episode via mr-active-001 alias on CAP record (ma_ho_so set, ma_ho_so_man null)")
        void createEpisode_mrActiveAliasCap_setsMedicalRecordIdOnly() {
            OffsetDateTime occurredAt = OffsetDateTime.parse("2026-12-01T02:00:00Z");
            when(medicalRecordRepository.findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_PERSON_ID), any()))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));
            when(skinLesionEpisodeRepository.saveAndFlush(any(SkinLesionEpisode.class))).thenAnswer(inv -> {
                SkinLesionEpisode saved = inv.getArgument(0);
                saved.setSkinLesionEpisodeId(EPISODE_ID);
                return saved;
            });

            SlideLesionEpisodeResponse res = service.createEpisode(SlideLesionEpisodeRequest.builder()
                    .medicalRecordId("mr-active-001")
                    .name("  Bùng phát tối thứ Hai ")
                    .occurredAt(occurredAt)
                    .contextTags(List.of("Sau ăn hải sản", "Căng thẳng"))
                    .contextOther("Gió lạnh")
                    .medicationName("Cetirizine 10mg")
                    .medicationTakenAgo(BigDecimal.valueOf(2))
                    .medicationUnit("HOUR")
                    .description("Nổi nhiều vùng tay")
                    .build());

            ArgumentCaptor<SkinLesionEpisode> captor = ArgumentCaptor.forClass(SkinLesionEpisode.class);
            verify(skinLesionEpisodeRepository).saveAndFlush(captor.capture());
            SkinLesionEpisode persisted = captor.getValue();
            assertThat(persisted.getPatientId()).isEqualTo(PATIENT_PERSON_ID);
            assertThat(persisted.getMedicalRecordId()).isEqualTo(RECORD_CAP_ID);
            assertThat(persisted.getChronicMedicalRecordId()).isNull();
            assertThat(persisted.getOnsetContext()).isEqualTo("[\"Sau ăn hải sản\",\"Căng thẳng\"]");
            assertThat(persisted.getDurationUnit()).isEqualTo("hour");

            assertThat(res.getId()).isEqualTo("201");
            assertThat(res.getMedicalRecordId()).isEqualTo("101");
            assertThat(res.getName()).isEqualTo("Bùng phát tối thứ Hai");
            assertThat(res.getContextTags()).containsExactly("Sau ăn hải sản", "Căng thẳng");
            assertThat(res.getMedicationTakenAgo()).isEqualByComparingTo("2");
            assertThat(res.getMedicationUnit()).isEqualTo("hour");
            assertThat(res.getCreatedAt()).isNotNull();
            assertThat(res.getUpdatedAt()).isNotNull();
        }

        @Test
        @DisplayName("Creates episode on MAN record setting both ma_ho_so and ma_ho_so_man")
        void createEpisode_manRecord_setsBothRecordColumns() {
            OffsetDateTime occurredAt = OffsetDateTime.parse("2026-12-01T02:00:00Z");
            when(medicalRecordRepository.findById(RECORD_MAN_ID))
                    .thenReturn(Optional.of(record(RECORD_MAN_ID, PATIENT_PERSON_ID, "MAN", "pending")));
            when(skinLesionEpisodeRepository.saveAndFlush(any(SkinLesionEpisode.class))).thenAnswer(inv -> {
                SkinLesionEpisode saved = inv.getArgument(0);
                saved.setSkinLesionEpisodeId(202L);
                return saved;
            });

            SlideLesionEpisodeResponse res = service.createEpisode(SlideLesionEpisodeRequest.builder()
                    .medicalRecordId(String.valueOf(RECORD_MAN_ID))
                    .name("Đợt mạn")
                    .occurredAt(occurredAt)
                    .build());

            ArgumentCaptor<SkinLesionEpisode> captor = ArgumentCaptor.forClass(SkinLesionEpisode.class);
            verify(skinLesionEpisodeRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getMedicalRecordId()).isEqualTo(RECORD_MAN_ID);
            assertThat(captor.getValue().getChronicMedicalRecordId()).isEqualTo(RECORD_MAN_ID);
            assertThat(res.getContextTags()).isEmpty();
        }

        @Test
        @DisplayName("Throws 9994 when patient has no active record for mr-active-001 or blank")
        void listAndCreate_noActiveRecord_throws9994() {
            when(medicalRecordRepository.findFirstByPatientIdAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_PERSON_ID), any())).thenReturn(Optional.empty());

            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.listEpisodes("mr-active-001", 1, 20));
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.listEpisodes(null, 1, 20));
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.createEpisode(SlideLesionEpisodeRequest.builder()
                    .medicalRecordId("mr-active-001")
                    .name("Đợt 1")
                    .occurredAt(OffsetDateTime.now())
                    .build()));
        }

        @Test
        @DisplayName("Throws 1010 on create/update/delete when MedicalRecord is completed or cancelled, and 1009 for foreign patient")
        void mutateEpisode_closedRecord1010AndForeign1009() {
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "completed")));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.createEpisode(SlideLesionEpisodeRequest.builder()
                    .medicalRecordId(String.valueOf(RECORD_CAP_ID))
                    .name("Đợt")
                    .occurredAt(OffsetDateTime.now())
                    .build()));

            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .episodeName("Cũ")
                    .onsetAt(OffsetDateTime.now())
                    .build();
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "cancelled")));

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.updateEpisode(String.valueOf(EPISODE_ID),
                    SlideLesionEpisodeRequest.builder().name("Mới").build()));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.deleteEpisode(String.valueOf(EPISODE_ID)));

            SkinLesionEpisode foreign = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(999L)
                    .patientId(OTHER_PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            when(skinLesionEpisodeRepository.findById(999L)).thenReturn(Optional.of(foreign));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.getEpisode("999"));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.updateEpisode("999",
                    SlideLesionEpisodeRequest.builder().name("Hack").build()));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.deleteEpisode("999"));
        }

        @Test
        @DisplayName("Doctor can list paginated episodes for a completed record (legacy COALESCE ma_ho_so_man)")
        void listEpisodes_doctorCompletedRecordWithLegacyChronicId_returnsPaginated() {
            authenticateAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "bac_si");
            when(medicalRecordRepository.findById(RECORD_MAN_ID))
                    .thenReturn(Optional.of(record(RECORD_MAN_ID, OTHER_PATIENT_PERSON_ID, "MAN", "completed")));

            OffsetDateTime created = OffsetDateTime.parse("2026-12-01T01:00:00Z");
            SkinLesionEpisode legacy = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(OTHER_PATIENT_PERSON_ID)
                    .chronicMedicalRecordId(RECORD_MAN_ID)
                    .episodeName("Đợt cũ")
                    .onsetAt(created)
                    .onsetContext("Sau ăn")
                    .createdAt(created)
                    .updatedAt(created)
                    .build();
            when(skinLesionEpisodeRepository.findByRecordIdForSlide(eq(RECORD_MAN_ID), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(legacy)));

            SlideLesionPageResponse page = service.listEpisodes(String.valueOf(RECORD_MAN_ID), 1, 20);
            assertThat(page.getPage()).isEqualTo(1);
            assertThat(page.getLimit()).isEqualTo(20);
            assertThat(page.getTotalRecords()).isEqualTo(1);
            assertThat(page.getTotalPages()).isEqualTo(1);
            assertThat(page.getItems()).hasSize(1);
            assertThat(page.getItems().get(0).getMedicalRecordId()).isEqualTo(String.valueOf(RECORD_MAN_ID));
            assertThat(page.getItems().get(0).getContextTags()).containsExactly("Sau ăn");
        }

        @Test
        @DisplayName("Delete episode cascades child photos and locations before deleting episode")
        void deleteEpisode_activeRecord_cascadesChildrenInOrder() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));

            service.deleteEpisode(String.valueOf(EPISODE_ID));

            verify(lesionPhotoRepository).deleteBySkinLesionEpisodeId(EPISODE_ID);
            verify(lesionLocationRepository).deleteBySkinLesionEpisodeId(EPISODE_ID);
            verify(skinLesionEpisodeRepository).delete(ep);
            verify(skinLesionEpisodeRepository).flush();
        }

        @Test
        @DisplayName("Update episode preserves omitted fields, clears explicit nulls, and validates pagination")
        void updateEpisode_partialAndExplicitNull_andPaginationValidation() {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T02:00:00Z");
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .episodeName("Tên cũ")
                    .onsetAt(ts)
                    .onsetContext("[\"Stress\"]")
                    .medicationUsedNearOnset("Cetirizine")
                    .medicationUseDurationBeforeOnset("2")
                    .durationUnit("hour")
                    .episodeDetails("Mô tả cũ")
                    .createdAt(ts)
                    .updatedAt(ts)
                    .build();
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));
            when(skinLesionEpisodeRepository.saveAndFlush(any(SkinLesionEpisode.class))).thenAnswer(inv -> inv.getArgument(0));

            SlideLesionEpisodeRequest req = new SlideLesionEpisodeRequest();
            req.setName("Tên mới");
            req.setMedicationName(null);
            req.setDescription(null);

            SlideLesionEpisodeResponse updated = service.updateEpisode(String.valueOf(EPISODE_ID), req);
            assertThat(updated.getName()).isEqualTo("Tên mới");
            assertThat(updated.getContextTags()).containsExactly("Stress");
            assertThat(updated.getMedicationName()).isNull();
            assertThat(updated.getDescription()).isNull();
            assertThat(updated.getMedicationUnit()).isEqualTo("hour");

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.listEpisodes("mr-active-001", 0, 20));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.listEpisodes("mr-active-001", 1, 101));

            authenticateAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "bac_si");
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.listEpisodes("mr-active-001", 1, 20));
        }
    }

    @Nested
    @DisplayName("Tier 2 - Lesion Locations")
    class LocationTests {

        private static final long LOCATION_ID = 301L;

        @Test
        @DisplayName("Creates location with description, context_tags, and medication fields")
        void createLocation_validEpisode_persistsAllFields() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));
            when(lesionLocationRepository.saveAndFlush(any(LesionLocation.class))).thenAnswer(inv -> {
                LesionLocation saved = inv.getArgument(0);
                saved.setLesionLocationId(LOCATION_ID);
                return saved;
            });

            SlideLesionLocationResponse res = service.createLocation(SlideLesionLocationRequest.builder()
                    .episodeId(String.valueOf(EPISODE_ID))
                    .bodyPart("left_arm")
                    .contextTags(List.of("Vận động mạnh"))
                    .contextOther("Chạy bộ")
                    .medicationName("Fexofenadine")
                    .medicationTakenAgo(BigDecimal.valueOf(1.5))
                    .medicationUnit("day")
                    .description("Mặt trong cẳng tay trái")
                    .build());

            ArgumentCaptor<LesionLocation> captor = ArgumentCaptor.forClass(LesionLocation.class);
            verify(lesionLocationRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getDescription()).isEqualTo("Mặt trong cẳng tay trái");
            assertThat(captor.getValue().getOnsetContext()).isEqualTo("[\"Vận động mạnh\"]");
            assertThat(captor.getValue().getDurationUnit()).isEqualTo("day");
            assertThat(res.getId()).isEqualTo("301");
            assertThat(res.getEpisodeId()).isEqualTo("201");
            assertThat(res.getBodyPart()).isEqualTo("left_arm");
            assertThat(res.getMedicationTakenAgo()).isEqualByComparingTo("1.5");
            assertThat(res.getDescription()).isEqualTo("Mặt trong cẳng tay trái");
        }

        @Test
        @DisplayName("Lists locations for doctor even when parent record is completed; blocks patient write with 1010")
        void listAndMutateLocation_doctorReadAllowedAndClosedRecordThrows1010() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            LesionLocation loc = LesionLocation.builder()
                    .lesionLocationId(LOCATION_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .bodyLocation("chest")
                    .description("Ngực")
                    .createdAt(OffsetDateTime.parse("2026-12-01T02:00:00Z"))
                    .build();

            authenticateAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "bac_si");
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(lesionLocationRepository.findBySkinLesionEpisodeIdOrderByCreatedAtAscLesionLocationIdAsc(EPISODE_ID))
                    .thenReturn(List.of(loc));

            List<SlideLesionLocationResponse> list = service.listLocationsByEpisode(String.valueOf(EPISODE_ID));
            assertThat(list).hasSize(1);
            assertThat(list.get(0).getBodyPart()).isEqualTo("chest");
            assertThat(list.get(0).getContextTags()).isEmpty();

            authenticateAs(PATIENT_USER_ID, PATIENT_PERSON_ID, "benh_nhan");
            when(lesionLocationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(loc));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "completed")));

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.updateLocation(String.valueOf(LOCATION_ID),
                    SlideLesionLocationRequest.builder().description("Sửa").build()));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.deleteLocation(String.valueOf(LOCATION_ID)));
        }

        @Test
        @DisplayName("Delete location deletes child photos first and checks foreign patient 1009")
        void deleteLocation_activeRecord_deletesPhotosFirstAndForeignThrows1009() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            LesionLocation loc = LesionLocation.builder()
                    .lesionLocationId(LOCATION_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .bodyLocation("chest")
                    .build();

            when(lesionLocationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(loc));
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));

            service.deleteLocation(String.valueOf(LOCATION_ID));

            verify(lesionPhotoRepository).deleteByLesionLocationId(LOCATION_ID);
            verify(lesionLocationRepository).delete(loc);
            verify(lesionLocationRepository).flush();

            authenticateAs(999L, OTHER_PATIENT_PERSON_ID, "patient");
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.listLocationsByEpisode(String.valueOf(EPISODE_ID)));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.deleteLocation(String.valueOf(LOCATION_ID)));
        }
    }

    @Nested
    @DisplayName("Tier 3 - Lesion Photos")
    class PhotoTests {

        private static final long LOCATION_ID = 301L;
        private static final long ATTACHMENT_ID = 55L;
        private static final long PHOTO_ID = 401L;

        @Test
        @DisplayName("Creates photo, links null attachment.medicalRecordId, sets skinLesionEpisodeId, and resolves attachment.file_url")
        void createPhoto_bindsAttachmentMedicalRecordIdAndResolvesFileUrl() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            LesionLocation loc = LesionLocation.builder()
                    .lesionLocationId(LOCATION_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .bodyLocation("left_arm")
                    .build();
            Attachment att = Attachment.builder()
                    .attachmentId(ATTACHMENT_ID)
                    .accountId(PATIENT_USER_ID)
                    .medicalRecordId(null)
                    .storagePath("attachments/55.jpg")
                    .url("http://localhost:9000/drmayday/attachments/55.jpg")
                    .build();

            OffsetDateTime takenAt = OffsetDateTime.parse("2026-12-01T05:00:00Z");
            when(lesionLocationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(loc));
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(att));
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> inv.getArgument(0));
            when(storageService.resolvePublicUrl(ATTACHMENT_ID, att.getUrl(), att.getStoragePath()))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/55/content");
            when(lesionPhotoRepository.saveAndFlush(any(LesionPhoto.class))).thenAnswer(inv -> {
                LesionPhoto saved = inv.getArgument(0);
                saved.setPhotoId(PHOTO_ID);
                return saved;
            });

            SlideLesionPhotoResponse res = service.createPhoto(SlideLesionPhotoRequest.builder()
                    .locationId(String.valueOf(LOCATION_ID))
                    .attachmentId(String.valueOf(ATTACHMENT_ID))
                    .milestone("PEAK")
                    .takenAt(takenAt)
                    .itchScore(7)
                    .painScore(3)
                    .burnScore(4)
                    .hivesCount(12)
                    .localAuas(new BigDecimal("4.5"))
                    .annotatedUrl("http://localhost:8000/annotated/55.png")
                    .build());

            assertThat(att.getMedicalRecordId()).isEqualTo(RECORD_CAP_ID);
            verify(attachmentRepository).saveAndFlush(att);

            ArgumentCaptor<LesionPhoto> captor = ArgumentCaptor.forClass(LesionPhoto.class);
            verify(lesionPhotoRepository).saveAndFlush(captor.capture());
            LesionPhoto persisted = captor.getValue();
            assertThat(persisted.getSkinLesionEpisodeId()).isEqualTo(EPISODE_ID);
            assertThat(persisted.getLesionLocationId()).isEqualTo(LOCATION_ID);
            assertThat(persisted.getProgressionMilestone()).isEqualTo("peak");
            assertThat(persisted.getImageUrl()).isEqualTo("http://localhost:8080/api/v1/image-attachments/55/content");
            assertThat(persisted.getAnnotatedUrl()).isEqualTo("http://localhost:8000/annotated/55.png");

            assertThat(res.getId()).isEqualTo("401");
            assertThat(res.getAttachment()).isNotNull();
            assertThat(res.getAttachment().getId()).isEqualTo("55");
            assertThat(res.getAttachment().getFileUrl()).isEqualTo("http://localhost:8080/api/v1/image-attachments/55/content");
            assertThat(res.getMilestone()).isEqualTo("peak");
            assertThat(res.getItchScore()).isEqualTo(7);
            assertThat(res.getHivesCount()).isEqualTo(12);
            assertThat(res.getLocalAuas()).isEqualByComparingTo("4.5");
        }

        @Test
        @DisplayName("Validates milestone, NRS 0..10, and attachment ownership (1009)")
        void createPhoto_invalidMilestoneScoreOrForeignAttachment_throwsExpectedError() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            LesionLocation loc = LesionLocation.builder()
                    .lesionLocationId(LOCATION_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .build();
            when(lesionLocationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(loc));
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPhoto(SlideLesionPhotoRequest.builder()
                    .locationId(String.valueOf(LOCATION_ID))
                    .attachmentId(String.valueOf(ATTACHMENT_ID))
                    .milestone("other")
                    .takenAt(OffsetDateTime.now())
                    .itchScore(5).painScore(2).burnScore(1)
                    .build()));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPhoto(SlideLesionPhotoRequest.builder()
                    .locationId(String.valueOf(LOCATION_ID))
                    .attachmentId(String.valueOf(ATTACHMENT_ID))
                    .milestone("start")
                    .takenAt(OffsetDateTime.now())
                    .itchScore(11).painScore(2).burnScore(1)
                    .build()));

            Attachment foreignDraftAtt = Attachment.builder()
                    .attachmentId(ATTACHMENT_ID)
                    .accountId(999L)
                    .medicalRecordId(null)
                    .build();
            when(attachmentRepository.findById(ATTACHMENT_ID)).thenReturn(Optional.of(foreignDraftAtt));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.createPhoto(SlideLesionPhotoRequest.builder()
                    .locationId(String.valueOf(LOCATION_ID))
                    .attachmentId(String.valueOf(ATTACHMENT_ID))
                    .milestone("start")
                    .takenAt(OffsetDateTime.now())
                    .itchScore(5).painScore(2).burnScore(1)
                    .build()));
        }

        @Test
        @DisplayName("Lists photos for doctor with batch-loaded attachments; blocks update/delete on closed record (1010) and deletes photo without deleting attachment")
        void listUpdateDeletePhoto_doctorReadAndClosed1010AndDeletePreservesAttachment() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            LesionLocation loc = LesionLocation.builder()
                    .lesionLocationId(LOCATION_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .build();
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T05:00:00Z");
            LesionPhoto photo = LesionPhoto.builder()
                    .photoId(PHOTO_ID)
                    .attachmentId(ATTACHMENT_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .lesionLocationId(LOCATION_ID)
                    .progressionMilestone("normal")
                    .photographedAt(ts)
                    .itchNrsScore((short) 2)
                    .painNrsScore((short) 1)
                    .burningNrsScore((short) 0)
                    .imageUrl("http://localhost:8080/api/v1/image-attachments/55/content")
                    .createdAt(ts)
                    .updatedAt(ts)
                    .build();
            Attachment att = Attachment.builder()
                    .attachmentId(ATTACHMENT_ID)
                    .storagePath("attachments/55.jpg")
                    .url("http://localhost:9000/drmayday/attachments/55.jpg")
                    .build();

            authenticateAs(DOCTOR_USER_ID, DOCTOR_PERSON_ID, "bac_si");
            when(lesionLocationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(loc));
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(lesionPhotoRepository.findByLesionLocationIdOrderByPhotographedAtAscPhotoIdAsc(LOCATION_ID))
                    .thenReturn(List.of(photo));
            when(attachmentRepository.findAllById(any())).thenReturn(List.of(att));
            when(storageService.resolvePublicUrl(ATTACHMENT_ID, att.getUrl(), att.getStoragePath()))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/55/content");

            List<SlideLesionPhotoResponse> photos = service.listPhotosByLocation(String.valueOf(LOCATION_ID));
            assertThat(photos).hasSize(1);
            assertThat(photos.get(0).getAttachment().getFileUrl())
                    .isEqualTo("http://localhost:8080/api/v1/image-attachments/55/content");

            authenticateAs(PATIENT_USER_ID, PATIENT_PERSON_ID, "benh_nhan");
            when(lesionPhotoRepository.findById(PHOTO_ID)).thenReturn(Optional.of(photo));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "completed")));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.updatePhoto(String.valueOf(PHOTO_ID),
                    SlideLesionPhotoRequest.builder().itchScore(4).build()));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.deletePhoto(String.valueOf(PHOTO_ID)));

            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));
            service.deletePhoto(String.valueOf(PHOTO_ID));
            verify(lesionPhotoRepository).delete(photo);
            verify(lesionPhotoRepository).flush();
        }

        @Test
        @DisplayName("Update photo swaps attachment and binds medicalRecordId while clearing annotated_url when explicit null")
        void updatePhoto_swapsAttachmentAndClearsAnnotatedUrl() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T05:00:00Z");
            LesionPhoto photo = LesionPhoto.builder()
                    .photoId(PHOTO_ID)
                    .attachmentId(ATTACHMENT_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .lesionLocationId(LOCATION_ID)
                    .progressionMilestone("start")
                    .photographedAt(ts)
                    .itchNrsScore((short) 4)
                    .painNrsScore((short) 2)
                    .burningNrsScore((short) 1)
                    .annotatedUrl("http://localhost:8000/old.png")
                    .createdAt(ts)
                    .updatedAt(ts)
                    .build();
            Attachment newAtt = Attachment.builder()
                    .attachmentId(77L)
                    .accountId(PATIENT_USER_ID)
                    .medicalRecordId(null)
                    .storagePath("attachments/77.jpg")
                    .url("http://localhost:9000/drmayday/attachments/77.jpg")
                    .build();

            when(lesionPhotoRepository.findById(PHOTO_ID)).thenReturn(Optional.of(photo));
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));
            when(attachmentRepository.findById(77L)).thenReturn(Optional.of(newAtt));
            when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(inv -> inv.getArgument(0));
            when(storageService.resolvePublicUrl(77L, newAtt.getUrl(), newAtt.getStoragePath()))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/77/content");
            when(lesionPhotoRepository.saveAndFlush(any(LesionPhoto.class))).thenAnswer(inv -> inv.getArgument(0));

            SlideLesionPhotoRequest req = new SlideLesionPhotoRequest();
            req.setAttachmentId("77");
            req.setItchScore(8);
            req.setAnnotatedUrl(null);

            SlideLesionPhotoResponse res = service.updatePhoto(String.valueOf(PHOTO_ID), req);
            assertThat(newAtt.getMedicalRecordId()).isEqualTo(RECORD_CAP_ID);
            assertThat(res.getAttachmentId()).isEqualTo("77");
            assertThat(res.getAttachment().getFileUrl()).isEqualTo("http://localhost:8080/api/v1/image-attachments/77/content");
            assertThat(res.getItchScore()).isEqualTo(8);
            assertThat(res.getAnnotatedUrl()).isNull();
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects non-HTTP(S) annotated_url schemes to prevent stored XSS")
        void createAndUpdatePhoto_nonHttpAnnotatedUrl_throwsInvalidParameterValue() {
            SkinLesionEpisode ep = SkinLesionEpisode.builder()
                    .skinLesionEpisodeId(EPISODE_ID)
                    .patientId(PATIENT_PERSON_ID)
                    .medicalRecordId(RECORD_CAP_ID)
                    .build();
            LesionLocation loc = LesionLocation.builder()
                    .lesionLocationId(LOCATION_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .build();
            when(lesionLocationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(loc));
            when(skinLesionEpisodeRepository.findById(EPISODE_ID)).thenReturn(Optional.of(ep));
            when(medicalRecordRepository.findById(RECORD_CAP_ID))
                    .thenReturn(Optional.of(record(RECORD_CAP_ID, PATIENT_PERSON_ID, "CAP", "in_progress")));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPhoto(SlideLesionPhotoRequest.builder()
                    .locationId(String.valueOf(LOCATION_ID))
                    .attachmentId(String.valueOf(ATTACHMENT_ID))
                    .milestone("start")
                    .takenAt(OffsetDateTime.now())
                    .itchScore(4).painScore(1).burnScore(0)
                    .annotatedUrl("javascript:alert(1)")
                    .build()));

            LesionPhoto existing = LesionPhoto.builder()
                    .photoId(PHOTO_ID)
                    .lesionLocationId(LOCATION_ID)
                    .skinLesionEpisodeId(EPISODE_ID)
                    .attachmentId(ATTACHMENT_ID)
                    .build();
            when(lesionPhotoRepository.findById(PHOTO_ID)).thenReturn(Optional.of(existing));

            SlideLesionPhotoRequest updateReq = new SlideLesionPhotoRequest();
            updateReq.setAnnotatedUrl("data:text/html,<script>alert(1)</script>");
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.updatePhoto(String.valueOf(PHOTO_ID), updateReq));
        }
    }
}
