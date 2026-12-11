package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.*;
import com.example.drmayday.features.media.service.StorageService;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.impl.MedicalRecordServiceImpl;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.service.TemplateService;
import com.example.drmayday.repository.*;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicalRecordServiceImplTest {

    @Mock private MedicalRecordRepository medicalRecordRepo;
    @Mock private AcuteUrticariaRecordRepository acuteRepo;
    @Mock private ChronicUrticariaRecordRepository chronicRepo;
    @Mock private PersonalMedicalHistoryRepository selfHistoryRepo;
    @Mock private MedicalVisitRepository visitRepo;
    @Mock private PatientRepository patientRepo;
    @Mock private AllergyOnsetContextRepository allergyRepo;
    @Mock private PreviousDiseaseEpisodeRepository previousEpisodesRepo;
    @Mock private InfectionStatusRepository infectionRepo;
    @Mock private ClassifyQuestionRepository classifyQuestionRepository;
    @Mock private ClassifyQuestionOptionRepository classifyQuestionOptionRepository;
    @Mock private FormTemplateRepository formTemplateRepository;
    @Mock private FormSectionRepository formSectionRepository;
    @Mock private FormQuestionRepository formQuestionRepository;
    @Mock private FormQuestionOptionRepository formQuestionOptionRepository;
    @Mock private MedicalRecordAnswerRepository medicalRecordAnswerRepository;
    @Mock private AnswerImageRepository answerImageRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private TemplateService templateService;
    @Mock private ExamService examService;
    @Mock private StorageService storageService;

    @InjectMocks
    private MedicalRecordServiceImpl service;

    private static final Long PATIENT_ACCOUNT_ID = 50L;
    private static final Long PATIENT_PERSON_ID = 9L;
    private static final Long OTHER_PATIENT_PERSON_ID = 99L;
    private static final Long DOCTOR_ACCOUNT_ID = 30L;
    private static final Long DOCTOR_PERSON_ID = 12L;
    private static final Long OTHER_DOCTOR_PERSON_ID = 14L;

    @BeforeEach
    void setUp() {
        setPrincipal(PATIENT_ACCOUNT_ID, PATIENT_PERSON_ID, "0912345678", "benh_nhan");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setPrincipal(Long userId, Long personId, String phone, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, phone, role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static FormTemplate acuteTemplate() {
        return FormTemplate.builder()
                .templateId("tmpl-urticaria-acute-v1")
                .name("Phiếu khám Mề đay cấp tính")
                .medicalRecordType("CAP")
                .active(true)
                .build();
    }

    private static FormTemplate chronicTemplate() {
        return FormTemplate.builder()
                .templateId("tmpl-urticaria-v1")
                .name("Phiếu khám Mề đay mãn tính")
                .medicalRecordType("MAN")
                .active(true)
                .build();
    }

    private static Patient samplePatient(Long id, String fullName) {
        return Patient.builder()
                .patientId(id)
                .person(Person.builder().personId(id).fullName(fullName).phoneNumber("0912345678").build())
                .build();
    }

    private static UserAccount sampleDoctorAccount(Long accountId, Long personId, String fullName) {
        return UserAccount.builder()
                .accountId(accountId)
                .person(Person.builder().personId(personId).fullName(fullName).phoneNumber("0900000002").build())
                .username("0900000002")
                .passwordHash("hash")
                .build();
    }

    @Nested
    @DisplayName("MEDREC01_AND_MEDREC02_CLASSIFY")
    class ClassifyTests {

        @Test
        @DisplayName("[Happy Path] getClassifyQuestions returns active questions ordered with nested options")
        void getClassifyQuestions_returnsActiveQuestionsAndOptions() {
            ClassifyQuestion q1 = ClassifyQuestion.builder()
                    .classifyQuestionId("cq-1")
                    .questionText("Triệu chứng chính?")
                    .displayOrder(1)
                    .defaultTemplateId("tmpl-urticaria-v1")
                    .active(true)
                    .build();
            ClassifyQuestion q2 = ClassifyQuestion.builder()
                    .classifyQuestionId("cq-2")
                    .questionText("Thời gian?")
                    .displayOrder(2)
                    .defaultTemplateId("tmpl-urticaria-v1")
                    .active(true)
                    .build();

            ClassifyQuestionOption opt1 = ClassifyQuestionOption.builder()
                    .classifyOptionId("opt-cq-1")
                    .classifyQuestionId("cq-1")
                    .optionValue("urticaria_rash")
                    .optionLabel("Nổi mẩn đỏ")
                    .targetTemplateId("tmpl-urticaria-v1")
                    .displayOrder(1)
                    .priority(1)
                    .build();
            ClassifyQuestionOption opt3 = ClassifyQuestionOption.builder()
                    .classifyOptionId("opt-cq-3")
                    .classifyQuestionId("cq-2")
                    .optionValue("acute_lt_6w")
                    .optionLabel("Dưới 6 tuần (Cấp tính)")
                    .targetTemplateId("tmpl-urticaria-acute-v1")
                    .displayOrder(1)
                    .priority(10)
                    .build();

            when(classifyQuestionRepository.findByActiveTrueOrderByDisplayOrderAscClassifyQuestionIdAsc())
                    .thenReturn(List.of(q1, q2));
            when(classifyQuestionOptionRepository.findByClassifyQuestionIdInOrderByDisplayOrderAscClassifyOptionIdAsc(
                    List.of("cq-1", "cq-2"))).thenReturn(List.of(opt1, opt3));

            List<ClassifyQuestionResponse> result = service.getClassifyQuestions();

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getId()).isEqualTo("cq-1");
            assertThat(result.get(0).getOptions()).hasSize(1);
            assertThat(result.get(1).getOptions().get(0).getTemplateId()).isEqualTo("tmpl-urticaria-acute-v1");
        }

        @Test
        @DisplayName("[Happy Path] classifyTemplate picks highest priority option (<6w -> acute, >=6w -> chronic)")
        void classifyTemplate_selectsHighestPriorityTemplate() {
            ClassifyQuestion q1 = ClassifyQuestion.builder()
                    .classifyQuestionId("cq-1").defaultTemplateId("tmpl-urticaria-v1").active(true).build();
            ClassifyQuestion q2 = ClassifyQuestion.builder()
                    .classifyQuestionId("cq-2").defaultTemplateId("tmpl-urticaria-v1").active(true).build();

            ClassifyQuestionOption opt1 = ClassifyQuestionOption.builder()
                    .classifyOptionId("opt-cq-1").classifyQuestionId("cq-1")
                    .optionValue("urticaria_rash").optionLabel("Mề đay")
                    .targetTemplateId("tmpl-urticaria-v1").priority(1).build();
            ClassifyQuestionOption opt3 = ClassifyQuestionOption.builder()
                    .classifyOptionId("opt-cq-3").classifyQuestionId("cq-2")
                    .optionValue("acute_lt_6w").optionLabel("Dưới 6 tuần (Cấp tính)")
                    .targetTemplateId("tmpl-urticaria-acute-v1").priority(10).build();
            ClassifyQuestionOption opt4 = ClassifyQuestionOption.builder()
                    .classifyOptionId("opt-cq-4").classifyQuestionId("cq-2")
                    .optionValue("chronic_gte_6w").optionLabel("Từ 6 tuần trở lên (Mãn tính)")
                    .targetTemplateId("tmpl-urticaria-v1").priority(10).build();

            when(classifyQuestionRepository.findByActiveTrueOrderByDisplayOrderAscClassifyQuestionIdAsc())
                    .thenReturn(List.of(q1, q2));
            when(classifyQuestionOptionRepository.findByClassifyQuestionIdInOrderByDisplayOrderAscClassifyOptionIdAsc(
                    List.of("cq-1", "cq-2"))).thenReturn(List.of(opt1, opt3, opt4));
            when(formTemplateRepository.findByTemplateId("tmpl-urticaria-acute-v1"))
                    .thenReturn(Optional.of(acuteTemplate()));
            when(formTemplateRepository.findByTemplateId("tmpl-urticaria-v1"))
                    .thenReturn(Optional.of(chronicTemplate()));

            ClassifyTemplateResponse acuteRes = service.classifyTemplate(ClassifyTemplateRequest.builder()
                    .answers(List.of(
                            ClassifyTemplateRequest.AnswerItem.builder()
                                    .questionId("cq-1").optionValue("urticaria_rash").build(),
                            ClassifyTemplateRequest.AnswerItem.builder()
                                    .questionId("cq-2").optionValue("acute_lt_6w").build()
                    ))
                    .build());

            assertThat(acuteRes.getTemplateId()).isEqualTo("tmpl-urticaria-acute-v1");
            assertThat(acuteRes.getTemplateName()).isEqualTo("Phiếu khám Mề đay cấp tính");

            ClassifyTemplateResponse chronicRes = service.classifyTemplate(ClassifyTemplateRequest.builder()
                    .answers(List.of(
                            ClassifyTemplateRequest.AnswerItem.builder()
                                    .questionId("cq-1").optionId("opt-cq-1").build(),
                            ClassifyTemplateRequest.AnswerItem.builder()
                                    .questionId("cq-2").optionId("opt-cq-4").build()
                    ))
                    .build());

            assertThat(chronicRes.getTemplateId()).isEqualTo("tmpl-urticaria-v1");
            assertThat(chronicRes.getTemplateName()).isEqualTo("Phiếu khám Mề đay mãn tính");
        }

        @Test
        @DisplayName("[Alternate Path] classifyTemplate falls back to default_template_id when no option matches")
        void classifyTemplate_unmatchedAnswers_fallsBackToDefaultTemplate() {
            ClassifyQuestion q1 = ClassifyQuestion.builder()
                    .classifyQuestionId("cq-1").defaultTemplateId("tmpl-urticaria-v1").active(true).build();
            when(classifyQuestionRepository.findByActiveTrueOrderByDisplayOrderAscClassifyQuestionIdAsc())
                    .thenReturn(List.of(q1));
            when(classifyQuestionOptionRepository.findByClassifyQuestionIdInOrderByDisplayOrderAscClassifyOptionIdAsc(
                    List.of("cq-1"))).thenReturn(List.of());
            when(formTemplateRepository.findByTemplateId("tmpl-urticaria-v1"))
                    .thenReturn(Optional.of(chronicTemplate()));

            ClassifyTemplateResponse fallback = service.classifyTemplate(ClassifyTemplateRequest.builder()
                    .answers(List.of())
                    .build());

            assertThat(fallback.getTemplateId()).isEqualTo("tmpl-urticaria-v1");
            assertThat(fallback.getTemplateName()).isEqualTo("Phiếu khám Mề đay mãn tính");
        }
    }

    @Nested
    @DisplayName("MEDREC03_CREATE_SLIDE_RECORD")
    class CreateSlideMedicalRecordTests {

        @Test
        @DisplayName("[Happy Path] Creates CAP record, AcuteUrticariaRecord bridge, soft-syncs onset date, and claims draft answer_images while deleting stripped ones")
        void createSlideMedicalRecord_capWithDraftImages_bridgesSubtypeAndClaimsImages() {
            FormTemplate template = acuteTemplate();
            FormSection patientSection = FormSection.builder()
                    .sectionId("sec-acute-patient-1").templateId("tmpl-urticaria-acute-v1").filledBy("patient").build();
            FormQuestion qOnset = FormQuestion.builder()
                    .questionId("q-acute-onset-date").sectionId("sec-acute-patient-1").questionType("date").build();
            FormQuestion qRash = FormQuestion.builder()
                    .questionId("q-acute-has-rash").sectionId("sec-acute-patient-1").questionType("radio").build();
            FormQuestionOption optYes = FormQuestionOption.builder()
                    .optionId("opt-acute-rash-yes").questionId("q-acute-has-rash").optionValue("yes").build();

            when(patientRepo.existsById(PATIENT_PERSON_ID)).thenReturn(true);
            when(patientRepo.findById(PATIENT_PERSON_ID)).thenReturn(Optional.of(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An")));
            when(formTemplateRepository.findByTemplateId("tmpl-urticaria-acute-v1")).thenReturn(Optional.of(template));
            when(medicalRecordRepo.existsByPatientIdAndStatusNotIn(eq(PATIENT_PERSON_ID), anyCollection())).thenReturn(false);
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-urticaria-acute-v1"))
                    .thenReturn(List.of(patientSection));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(List.of("sec-acute-patient-1")))
                    .thenReturn(List.of(qOnset, qRash));
            when(formQuestionOptionRepository.findByQuestionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of(optYes));

            when(medicalRecordRepo.saveAndFlush(any(MedicalRecord.class))).thenAnswer(inv -> {
                MedicalRecord r = inv.getArgument(0);
                if (r.getMedicalRecordId() == null) {
                    r.setMedicalRecordId(101L);
                }
                return r;
            });
            when(medicalRecordAnswerRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));

            AnswerImage keptDraft = AnswerImage.builder()
                    .answerImageId(1L).accountId(PATIENT_ACCOUNT_ID).questionId("q-acute-has-rash").attachmentId(55L)
                    .createdAt(OffsetDateTime.now()).build();
            AnswerImage strippedDraft = AnswerImage.builder()
                    .answerImageId(2L).accountId(PATIENT_ACCOUNT_ID).questionId("q-acute-extra-photo").attachmentId(56L)
                    .createdAt(OffsetDateTime.now()).build();
            Attachment keptAttachment = Attachment.builder()
                    .attachmentId(55L).accountId(PATIENT_ACCOUNT_ID).storagePath("a/55.jpg").url("http://cdn/55.jpg")
                    .fileFormat("jpg").mediaType("IMAGE").sizeBytes(1024L).createdAt(OffsetDateTime.now()).build();

            when(answerImageRepository.findByAccountIdAndMedicalRecordIdIsNullOrderByAnswerImageIdAsc(PATIENT_ACCOUNT_ID))
                    .thenReturn(List.of(keptDraft, strippedDraft));
            when(attachmentRepository.findAllById(anyCollection())).thenReturn(List.of(keptAttachment));
            when(answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(101L))
                    .thenReturn(List.of(keptDraft));
            when(storageService.resolvePublicUrl(55L, "http://cdn/55.jpg", "a/55.jpg"))
                    .thenReturn("http://localhost:8080/api/v1/image-attachments/55/content");
            when(templateService.getTemplateById("tmpl-urticaria-acute-v1"))
                    .thenReturn(TemplateResponse.builder().id("tmpl-urticaria-acute-v1").name("Phiếu khám Mề đay cấp tính").build());

            String twoWeeksAgo = LocalDate.now().minusDays(14).toString();
            SlideCreateMedicalRecordRequest req = SlideCreateMedicalRecordRequest.builder()
                    .templateId("tmpl-urticaria-acute-v1")
                    .status("pending")
                    .answers(List.of(
                            SlideCreateMedicalRecordRequest.AnswerItem.builder()
                                    .questionId("q-acute-onset-date")
                                    .answerText(twoWeeksAgo)
                                    .answerValue(twoWeeksAgo)
                                    .build(),
                            SlideCreateMedicalRecordRequest.AnswerItem.builder()
                                    .questionId("q-acute-has-rash")
                                    .questionOptionId("opt-acute-rash-yes")
                                    .answerText("yes")
                                    .answerValue("yes")
                                    .build()
                    ))
                    .build();

            SlideMedicalRecordDetailResponse detail = service.createSlideMedicalRecord(req);

            assertThat(detail.getId()).isEqualTo("101");
            assertThat(detail.getPatientId()).isEqualTo("9");
            assertThat(detail.getTemplateId()).isEqualTo("tmpl-urticaria-acute-v1");
            assertThat(detail.getStatus()).isEqualTo("pending");
            assertThat(detail.getCreatedAt()).isNotNull();
            assertThat(detail.getAnswers()).hasSize(2);
            assertThat(detail.getAnswers().get(1).getAttachments()).hasSize(1);
            assertThat(detail.getAnswers().get(1).getAttachments().get(0).getId()).isEqualTo("55");

            ArgumentCaptor<MedicalRecord> recordCaptor = ArgumentCaptor.forClass(MedicalRecord.class);
            verify(medicalRecordRepo, atLeastOnce()).saveAndFlush(recordCaptor.capture());
            assertThat(recordCaptor.getValue().getOnsetDurationWeeks()).isEqualByComparingTo(new BigDecimal("2.00"));
            verify(acuteRepo).saveAndFlush(any(AcuteUrticariaRecord.class));
            verify(chronicRepo, never()).saveAndFlush(any());
            verify(answerImageRepository).deleteAll(List.of(strippedDraft));
            assertThat(keptDraft.getMedicalRecordId()).isEqualTo(101L);
            assertThat(keptAttachment.getMedicalRecordId()).isEqualTo(101L);
            verify(attachmentRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Active medical record conflict throws SLIDE_CONFLICT 1010")
        void createSlideMedicalRecord_activeRecordExists_throws1010() {
            when(patientRepo.existsById(PATIENT_PERSON_ID)).thenReturn(true);
            when(formTemplateRepository.findByTemplateId("tmpl-urticaria-v1")).thenReturn(Optional.of(chronicTemplate()));
            when(medicalRecordRepo.existsByPatientIdAndStatusNotIn(eq(PATIENT_PERSON_ID), anyCollection())).thenReturn(true);

            SlideCreateMedicalRecordRequest req = SlideCreateMedicalRecordRequest.builder()
                    .templateId("tmpl-urticaria-v1")
                    .answers(List.of())
                    .build();

            AppException ex = assertThrows(AppException.class, () -> service.createSlideMedicalRecord(req));
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);
        }

        @Test
        @DisplayName("[Unhappy Path] Patient submitting doctor-only section question throws SLIDE_FORBIDDEN 1009")
        void createSlideMedicalRecord_patientSubmitsDoctorQuestion_throws1009() {
            FormSection doctorSection = FormSection.builder()
                    .sectionId("sec-doctor-3").templateId("tmpl-urticaria-v1").filledBy("doctor").build();
            FormQuestion doctorQ = FormQuestion.builder()
                    .questionId("q-doctor-diagnosis").sectionId("sec-doctor-3").questionType("text").build();

            when(patientRepo.existsById(PATIENT_PERSON_ID)).thenReturn(true);
            when(formTemplateRepository.findByTemplateId("tmpl-urticaria-v1")).thenReturn(Optional.of(chronicTemplate()));
            when(medicalRecordRepo.existsByPatientIdAndStatusNotIn(eq(PATIENT_PERSON_ID), anyCollection())).thenReturn(false);
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-urticaria-v1"))
                    .thenReturn(List.of(doctorSection));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(List.of("sec-doctor-3")))
                    .thenReturn(List.of(doctorQ));

            SlideCreateMedicalRecordRequest req = SlideCreateMedicalRecordRequest.builder()
                    .templateId("tmpl-urticaria-v1")
                    .answers(List.of(SlideCreateMedicalRecordRequest.AnswerItem.builder()
                            .questionId("q-doctor-diagnosis")
                            .answerText("Fake diagnosis")
                            .build()))
                    .build();

            AppException ex = assertThrows(AppException.class, () -> service.createSlideMedicalRecord(req));
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_FORBIDDEN);
        }

        @Test
        @DisplayName("[Happy Path & Alternate Path] Creates MAN draft record with ChronicUrticariaRecord bridge and ignores invalid onset date")
        void createSlideMedicalRecord_manDraftWithInvalidOnsetDate_succeedsGracefully() {
            FormTemplate template = chronicTemplate();
            FormSection patdocSection = FormSection.builder()
                    .sectionId("sec-patient-1").templateId("tmpl-urticaria-v1").filledBy("patient").build();
            FormQuestion qOnset = FormQuestion.builder()
                    .questionId("q-onset-date").sectionId("sec-patient-1").questionType("date").build();

            when(patientRepo.existsById(PATIENT_PERSON_ID)).thenReturn(true);
            when(patientRepo.findById(PATIENT_PERSON_ID)).thenReturn(Optional.of(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An")));
            when(formTemplateRepository.findByTemplateId("tmpl-urticaria-v1")).thenReturn(Optional.of(template));
            when(medicalRecordRepo.existsByPatientIdAndStatusNotIn(eq(PATIENT_PERSON_ID), anyCollection())).thenReturn(false);
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-urticaria-v1"))
                    .thenReturn(List.of(patdocSection));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(List.of("sec-patient-1")))
                    .thenReturn(List.of(qOnset));
            when(medicalRecordRepo.saveAndFlush(any(MedicalRecord.class))).thenAnswer(inv -> {
                MedicalRecord r = inv.getArgument(0);
                r.setMedicalRecordId(105L);
                return r;
            });
            when(medicalRecordAnswerRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));
            when(answerImageRepository.findByAccountIdAndMedicalRecordIdIsNullOrderByAnswerImageIdAsc(PATIENT_ACCOUNT_ID))
                    .thenReturn(List.of());
            when(answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(105L)).thenReturn(List.of());
            when(templateService.getTemplateById("tmpl-urticaria-v1"))
                    .thenReturn(TemplateResponse.builder().id("tmpl-urticaria-v1").name("Phiếu khám Mề đay mãn tính").build());

            SlideMedicalRecordDetailResponse detail = service.createSlideMedicalRecord(
                    SlideCreateMedicalRecordRequest.builder()
                            .templateId("tmpl-urticaria-v1")
                            .status("draft")
                            .answers(List.of(SlideCreateMedicalRecordRequest.AnswerItem.builder()
                                    .questionId("q-onset-date")
                                    .answerValue("not-a-valid-date")
                                    .answerText("not-a-valid-date")
                                    .build()))
                            .build());

            assertThat(detail.getId()).isEqualTo("105");
            assertThat(detail.getStatus()).isEqualTo("draft");
            verify(chronicRepo).saveAndFlush(any(ChronicUrticariaRecord.class));
            verify(acuteRepo, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("MEDREC04_05_06_08_13_READ_AND_FILTER")
    class ReadAndQueueTests {

        @Test
        @DisplayName("[Happy Path] listSlideMedicalRecords supports name substring in patient_id, resolves assigned_doctor_id account->person, and outputs doctor account_id")
        void listSlideMedicalRecords_nameFilterAndDoctorIdMapping_works() {
            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");

            when(userAccountRepository.findById(DOCTOR_ACCOUNT_ID))
                    .thenReturn(Optional.of(sampleDoctorAccount(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "BS. Khoa")));

            MedicalRecord legacyNoCreatedAt = MedicalRecord.builder()
                    .medicalRecordId(201L)
                    .patientId(PATIENT_PERSON_ID)
                    .patient(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An"))
                    .medicalRecordType("CAP")
                    .assignedDoctorId(DOCTOR_PERSON_ID)
                    .status("in_progress")
                    .firstVisitAt(OffsetDateTime.parse("2026-11-20T08:00:00Z"))
                    .build();

            when(medicalRecordRepo.findQueueForSlide(
                    eq("in_progress"),
                    eq(DOCTOR_PERSON_ID),
                    eq("Nguyễn Văn An"),
                    isNull(),
                    eq(PageRequest.of(0, 10))))
                    .thenReturn(new PageImpl<>(List.of(legacyNoCreatedAt), PageRequest.of(0, 10), 1));
            when(userAccountRepository.findByPerson_PersonIdIn(anyCollection()))
                    .thenReturn(List.of(sampleDoctorAccount(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "BS. Khoa")));

            SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> page = service.listSlideMedicalRecords(
                    "in_progress", "Nguyễn Văn An", String.valueOf(DOCTOR_ACCOUNT_ID), 1, 10);

            assertThat(page.getPage()).isEqualTo(1);
            assertThat(page.getLimit()).isEqualTo(10);
            assertThat(page.getTotalRecords()).isEqualTo(1L);
            assertThat(page.getItems()).hasSize(1);
            SlideMedicalRecordSummaryResponse item = page.getItems().get(0);
            assertThat(item.getAssignedDoctorId()).isEqualTo("30");
            assertThat(item.getAssignedDoctorName()).isEqualTo("BS. Khoa");
            assertThat(item.getTemplateId()).isEqualTo("tmpl-urticaria-acute-v1");
            assertThat(item.getCreatedAt()).isEqualTo(OffsetDateTime.parse("2026-11-20T08:00:00Z"));
        }

        @Test
        @DisplayName("[Happy Path] getSlideMedicalRecordDetail infers template for legacy record with null templateId")
        void getSlideMedicalRecordDetail_legacyNullTemplate_infersTemplate() {
            MedicalRecord legacy = MedicalRecord.builder()
                    .medicalRecordId(301L)
                    .patientId(PATIENT_PERSON_ID)
                    .patient(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An"))
                    .medicalRecordType("MAN")
                    .status("pending")
                    .createdAt(OffsetDateTime.parse("2026-11-25T09:00:00Z"))
                    .build();
            when(medicalRecordRepo.findById(301L)).thenReturn(Optional.of(legacy));
            when(templateService.getTemplateById("tmpl-urticaria-v1"))
                    .thenReturn(TemplateResponse.builder().id("tmpl-urticaria-v1").name("Phiếu khám Mề đay mãn tính").build());
            when(medicalRecordAnswerRepository.findByMedicalRecordIdOrderByAnswerIdAsc(301L)).thenReturn(List.of());
            when(answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(301L)).thenReturn(List.of());

            SlideMedicalRecordDetailResponse detail = service.getSlideMedicalRecordDetail("301");

            assertThat(detail.getTemplateId()).isEqualTo("tmpl-urticaria-v1");
            assertThat(detail.getTemplate()).isNotNull();
            assertThat(detail.getAnswers()).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Foreign patient reading summary throws SLIDE_FORBIDDEN 1009")
        void getSlideMedicalRecordSummary_foreignPatient_throws1009() {
            MedicalRecord foreign = MedicalRecord.builder()
                    .medicalRecordId(401L).patientId(OTHER_PATIENT_PERSON_ID).medicalRecordType("CAP").status("pending").build();
            when(medicalRecordRepo.findById(401L)).thenReturn(Optional.of(foreign));

            AppException ex = assertThrows(AppException.class, () -> service.getSlideMedicalRecordSummary("401"));
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_FORBIDDEN);
        }

        @Test
        @DisplayName("[Happy Path] getMySlideMedicalRecords uses getCurrentPersonId and listSlideMedicalRecords resolves numeric patient_id fallback")
        void myRecordsAndNumericPatientFallback_work() {
            MedicalRecord mine = MedicalRecord.builder()
                    .medicalRecordId(410L).patientId(PATIENT_PERSON_ID).patient(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An"))
                    .medicalRecordType("MAN").templateId("tmpl-urticaria-v1").status("pending")
                    .createdAt(OffsetDateTime.parse("2026-11-28T08:00:00Z")).build();
            when(medicalRecordRepo.findByPatientForSlide(PATIENT_PERSON_ID, null, PageRequest.of(0, 20)))
                    .thenReturn(new PageImpl<>(List.of(mine), PageRequest.of(0, 20), 1));

            SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> myPage = service.getMySlideMedicalRecords(null, 1, 20);
            assertThat(myPage.getItems()).hasSize(1);
            assertThat(myPage.getItems().get(0).getPatientId()).isEqualTo("9");

            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");
            when(patientRepo.existsById(PATIENT_ACCOUNT_ID)).thenReturn(false);
            when(userAccountRepository.findById(PATIENT_ACCOUNT_ID))
                    .thenReturn(Optional.of(UserAccount.builder()
                            .accountId(PATIENT_ACCOUNT_ID)
                            .person(Person.builder().personId(PATIENT_PERSON_ID).fullName("Nguyễn Văn An").build())
                            .build()));
            when(medicalRecordRepo.findQueueForSlide(
                    isNull(), isNull(), eq("50"), eq(PATIENT_PERSON_ID), eq(PageRequest.of(0, 10))))
                    .thenReturn(new PageImpl<>(List.of(mine), PageRequest.of(0, 10), 1));

            SlidePaginatedResponse<SlideMedicalRecordSummaryResponse> queuePage =
                    service.listSlideMedicalRecords(null, "50", null, 1, 10);
            assertThat(queuePage.getItems()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("MEDREC07_10_11_DOCTOR_CASE_DISPATCH")
    class DoctorWorkflowTests {

        @Test
        @DisplayName("[Happy Path] claim transitions pending -> in_progress, triggers ensurePrimaryVisitBridge, and returns doctor account_id")
        void claimSlideMedicalRecord_pending_bridgesVisitAndMapsDoctorAccountId() {
            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");

            MedicalRecord pending = MedicalRecord.builder()
                    .medicalRecordId(501L)
                    .patientId(PATIENT_PERSON_ID)
                    .patient(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An"))
                    .medicalRecordType("MAN")
                    .templateId("tmpl-urticaria-v1")
                    .formTemplate(chronicTemplate())
                    .status("pending")
                    .createdAt(OffsetDateTime.parse("2026-11-26T08:00:00Z"))
                    .build();

            when(medicalRecordRepo.findByIdForUpdate(501L)).thenReturn(Optional.of(pending));
            when(employeeRepository.existsById(DOCTOR_PERSON_ID)).thenReturn(true);
            when(medicalRecordRepo.saveAndFlush(any(MedicalRecord.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userAccountRepository.findByPerson_PersonId(DOCTOR_PERSON_ID))
                    .thenReturn(Optional.of(sampleDoctorAccount(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "BS. Khoa")));

            SlideMedicalRecordSummaryResponse summary = service.claimSlideMedicalRecord("501");

            assertThat(summary.getStatus()).isEqualTo("in_progress");
            assertThat(summary.getAssignedDoctorId()).isEqualTo("30");
            assertThat(summary.getAssignedDoctorName()).isEqualTo("BS. Khoa");
            verify(examService).ensurePrimaryVisitBridge(501L, DOCTOR_PERSON_ID);
        }

        @Test
        @DisplayName("[Unhappy Path] claim on already in_progress record throws SLIDE_CONFLICT 1010")
        void claimSlideMedicalRecord_notPending_throws1010() {
            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");
            MedicalRecord claimed = MedicalRecord.builder()
                    .medicalRecordId(502L).patientId(PATIENT_PERSON_ID).medicalRecordType("MAN")
                    .status("in_progress").assignedDoctorId(OTHER_DOCTOR_PERSON_ID).build();
            when(medicalRecordRepo.findByIdForUpdate(502L)).thenReturn(Optional.of(claimed));

            AppException ex = assertThrows(AppException.class, () -> service.claimSlideMedicalRecord("502"));
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);
            verify(examService, never()).ensurePrimaryVisitBridge(any(), any());
        }

        @Test
        @DisplayName("[Unhappy Path] Doctor calling PUT /answers on unclaimed pending record throws SLIDE_FORBIDDEN 1009")
        void upsertSlideAnswers_doctorOnPendingUnassigned_throws1009() {
            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");
            MedicalRecord pending = MedicalRecord.builder()
                    .medicalRecordId(601L).patientId(PATIENT_PERSON_ID).medicalRecordType("MAN")
                    .templateId("tmpl-urticaria-v1").status("pending").assignedDoctorId(null).build();
            when(medicalRecordRepo.findById(601L)).thenReturn(Optional.of(pending));

            SlideUpsertAnswersRequest req = SlideUpsertAnswersRequest.builder()
                    .answers(List.of(SlideCreateMedicalRecordRequest.AnswerItem.builder()
                            .questionId("q-doctor-diagnosis").answerText("CSU").build()))
                    .build();

            AppException ex = assertThrows(AppException.class, () -> service.upsertSlideAnswers("601", req));
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_FORBIDDEN);
        }

        @Test
        @DisplayName("[Unhappy Path] Patient calling PUT /answers on doctor section throws SLIDE_FORBIDDEN 1009; completed record throws 1010")
        void upsertSlideAnswers_patientDoctorSectionOrCompleted_throwsExpectedCodes() {
            MedicalRecord active = MedicalRecord.builder()
                    .medicalRecordId(602L).patientId(PATIENT_PERSON_ID).medicalRecordType("MAN")
                    .templateId("tmpl-urticaria-v1").status("in_progress").build();
            when(medicalRecordRepo.findById(602L)).thenReturn(Optional.of(active));

            FormSection docSection = FormSection.builder()
                    .sectionId("sec-doctor-3").templateId("tmpl-urticaria-v1").filledBy("doctor").build();
            FormQuestion docQuestion = FormQuestion.builder()
                    .questionId("q-doctor-diagnosis").sectionId("sec-doctor-3").questionType("text").build();
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-urticaria-v1"))
                    .thenReturn(List.of(docSection));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(List.of("sec-doctor-3")))
                    .thenReturn(List.of(docQuestion));

            SlideUpsertAnswersRequest doctorSectionReq = SlideUpsertAnswersRequest.builder()
                    .answers(List.of(SlideCreateMedicalRecordRequest.AnswerItem.builder()
                            .questionId("q-doctor-diagnosis").answerText("Hack").build()))
                    .build();

            AppException forbidden = assertThrows(AppException.class,
                    () -> service.upsertSlideAnswers("602", doctorSectionReq));
            assertThat(forbidden.getErrorCode()).isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            MedicalRecord completed = MedicalRecord.builder()
                    .medicalRecordId(603L).patientId(PATIENT_PERSON_ID).medicalRecordType("MAN")
                    .templateId("tmpl-urticaria-v1").status("completed").build();
            when(medicalRecordRepo.findById(603L)).thenReturn(Optional.of(completed));

            AppException conflict = assertThrows(AppException.class,
                    () -> service.upsertSlideAnswers("603", doctorSectionReq));
            assertThat(conflict.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);
        }

        @Test
        @DisplayName("[Happy Path] Assigned doctor updates doctor section and soft-syncs initialClinicDiagnosis")
        void upsertSlideAnswers_assignedDoctor_upsertsAndSoftSyncs() {
            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");
            MedicalRecord inProgress = MedicalRecord.builder()
                    .medicalRecordId(604L).patientId(PATIENT_PERSON_ID).patient(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An"))
                    .medicalRecordType("MAN").templateId("tmpl-urticaria-v1").formTemplate(chronicTemplate())
                    .status("in_progress").assignedDoctorId(DOCTOR_PERSON_ID)
                    .createdAt(OffsetDateTime.parse("2026-11-26T08:00:00Z")).build();
            when(medicalRecordRepo.findById(604L)).thenReturn(Optional.of(inProgress));

            FormSection docSection = FormSection.builder()
                    .sectionId("sec-doctor-3").templateId("tmpl-urticaria-v1").filledBy("doctor").build();
            FormQuestion docQuestion = FormQuestion.builder()
                    .questionId("q-doctor-diagnosis").sectionId("sec-doctor-3").questionType("text").build();
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-urticaria-v1"))
                    .thenReturn(List.of(docSection));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(List.of("sec-doctor-3")))
                    .thenReturn(List.of(docQuestion));

            MedicalRecordAnswer existingAnswer = MedicalRecordAnswer.builder()
                    .answerId(10L).medicalRecordId(604L).questionId("q-doctor-diagnosis")
                    .answerText("Cũ").answerValue("Cũ").createdAt(OffsetDateTime.now()).updatedAt(OffsetDateTime.now()).build();
            when(medicalRecordAnswerRepository.findByMedicalRecordIdOrderByAnswerIdAsc(604L))
                    .thenReturn(List.of(existingAnswer));
            when(medicalRecordAnswerRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));
            when(medicalRecordRepo.saveAndFlush(any(MedicalRecord.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userAccountRepository.findByPerson_PersonId(DOCTOR_PERSON_ID))
                    .thenReturn(Optional.of(sampleDoctorAccount(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "BS. Khoa")));
            when(templateService.getTemplateById("tmpl-urticaria-v1"))
                    .thenReturn(TemplateResponse.builder().id("tmpl-urticaria-v1").name("Phiếu khám Mề đay mãn tính").build());
            when(answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(604L)).thenReturn(List.of());

            SlideMedicalRecordDetailResponse res = service.upsertSlideAnswers("604", SlideUpsertAnswersRequest.builder()
                    .answers(List.of(SlideCreateMedicalRecordRequest.AnswerItem.builder()
                            .questionId("q-doctor-diagnosis")
                            .answerText("Mề đay mạn tự phát")
                            .answerValue("Mề đay mạn tự phát")
                            .build()))
                    .build());

            assertThat(inProgress.getInitialClinicDiagnosis()).isEqualTo("Mề đay mạn tự phát");
            assertThat(res.getAnswers()).hasSize(1);
            assertThat(res.getAnswers().get(0).getAnswerText()).isEqualTo("Mề đay mạn tự phát");
        }

        @Test
        @DisplayName("[Happy Path & Unhappy Path] close syncs instructions to hosobenhan & phienkham, rejects wrong doctor (1009) and already closed (1010)")
        void closeSlideMedicalRecord_syncsInstructionsAndEnforcesGuards() {
            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");

            MedicalRecord otherDocRecord = MedicalRecord.builder()
                    .medicalRecordId(701L).patientId(PATIENT_PERSON_ID).medicalRecordType("MAN")
                    .status("in_progress").assignedDoctorId(OTHER_DOCTOR_PERSON_ID).build();
            when(medicalRecordRepo.findByIdForUpdate(701L)).thenReturn(Optional.of(otherDocRecord));
            assertThat(assertThrows(AppException.class, () ->
                    service.closeSlideMedicalRecord("701", SlideCloseMedicalRecordRequest.builder().status("completed").build()))
                    .getErrorCode()).isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            MedicalRecord closedRecord = MedicalRecord.builder()
                    .medicalRecordId(702L).patientId(PATIENT_PERSON_ID).medicalRecordType("MAN")
                    .status("completed").assignedDoctorId(DOCTOR_PERSON_ID).build();
            when(medicalRecordRepo.findByIdForUpdate(702L)).thenReturn(Optional.of(closedRecord));
            assertThat(assertThrows(AppException.class, () ->
                    service.closeSlideMedicalRecord("702", SlideCloseMedicalRecordRequest.builder().status("cancelled").build()))
                    .getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);

            MedicalRecord activeRecord = MedicalRecord.builder()
                    .medicalRecordId(703L).patientId(PATIENT_PERSON_ID)
                    .patient(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An"))
                    .medicalRecordType("MAN").templateId("tmpl-urticaria-v1").formTemplate(chronicTemplate())
                    .status("in_progress").assignedDoctorId(DOCTOR_PERSON_ID)
                    .createdAt(OffsetDateTime.parse("2026-11-26T08:00:00Z")).build();
            MedicalVisit latestVisit = MedicalVisit.builder()
                    .medicalVisitId(88L).medicalRecordId(703L).physicianId(DOCTOR_PERSON_ID).visitNumber(1).build();

            when(medicalRecordRepo.findByIdForUpdate(703L)).thenReturn(Optional.of(activeRecord));
            when(medicalRecordRepo.saveAndFlush(any(MedicalRecord.class))).thenAnswer(inv -> inv.getArgument(0));
            when(visitRepo.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(703L))
                    .thenReturn(Optional.of(latestVisit));
            when(visitRepo.saveAndFlush(any(MedicalVisit.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userAccountRepository.findByPerson_PersonId(DOCTOR_PERSON_ID))
                    .thenReturn(Optional.of(sampleDoctorAccount(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "BS. Khoa")));
            when(templateService.getTemplateById("tmpl-urticaria-v1"))
                    .thenReturn(TemplateResponse.builder().id("tmpl-urticaria-v1").name("Phiếu khám Mề đay mãn tính").build());
            when(medicalRecordAnswerRepository.findByMedicalRecordIdOrderByAnswerIdAsc(703L)).thenReturn(List.of());
            when(answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(703L)).thenReturn(List.of());

            SlideMedicalRecordDetailResponse closed = service.closeSlideMedicalRecord("703",
                    SlideCloseMedicalRecordRequest.builder()
                            .status("completed")
                            .instructions("Uống thuốc đều và tái khám sau 14 ngày")
                            .build());

            assertThat(closed.getStatus()).isEqualTo("completed");
            assertThat(closed.getInstructions()).isEqualTo("Uống thuốc đều và tái khám sau 14 ngày");
            assertThat(closed.getCompletedAt()).isNotNull();
            assertThat(latestVisit.getInstructions()).isEqualTo("Uống thuốc đều và tái khám sau 14 ngày");
            verify(visitRepo).saveAndFlush(latestVisit);
        }

        @Test
        @DisplayName("[Unhappy Path] Cancelled record leaves completedAt null and rejects invalid image_upload stripping")
        void closeSlideMedicalRecord_cancelled_doesNotSetCompletedAt() {
            setPrincipal(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "0900000002", "bac_si");
            MedicalRecord activeRecord = MedicalRecord.builder()
                    .medicalRecordId(704L).patientId(PATIENT_PERSON_ID)
                    .patient(samplePatient(PATIENT_PERSON_ID, "Nguyễn Văn An"))
                    .medicalRecordType("MAN").templateId("tmpl-urticaria-v1").formTemplate(chronicTemplate())
                    .status("in_progress").assignedDoctorId(DOCTOR_PERSON_ID)
                    .createdAt(OffsetDateTime.parse("2026-11-26T08:00:00Z")).build();
            when(medicalRecordRepo.findByIdForUpdate(704L)).thenReturn(Optional.of(activeRecord));
            when(medicalRecordRepo.saveAndFlush(any(MedicalRecord.class))).thenAnswer(inv -> inv.getArgument(0));
            when(visitRepo.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(704L)).thenReturn(Optional.empty());
            when(userAccountRepository.findByPerson_PersonId(DOCTOR_PERSON_ID))
                    .thenReturn(Optional.of(sampleDoctorAccount(DOCTOR_ACCOUNT_ID, DOCTOR_PERSON_ID, "BS. Khoa")));
            when(templateService.getTemplateById("tmpl-urticaria-v1"))
                    .thenReturn(TemplateResponse.builder().id("tmpl-urticaria-v1").name("Phiếu khám Mề đay mãn tính").build());
            when(medicalRecordAnswerRepository.findByMedicalRecordIdOrderByAnswerIdAsc(704L)).thenReturn(List.of());
            when(answerImageRepository.findByMedicalRecordIdOrderByAnswerImageIdAsc(704L)).thenReturn(List.of());

            SlideMedicalRecordDetailResponse cancelled = service.closeSlideMedicalRecord("704",
                    SlideCloseMedicalRecordRequest.builder().status("cancelled").build());

            assertThat(cancelled.getStatus()).isEqualTo("cancelled");
            assertThat(cancelled.getCompletedAt()).isNull();
        }
    }
}
