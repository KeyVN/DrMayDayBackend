package com.example.drmayday.features.doctor.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.features.doctor.dto.CreateDoctorPatientRequest;
import com.example.drmayday.features.doctor.dto.DoctorPatientPageResponse;
import com.example.drmayday.features.doctor.dto.DoctorPatientResponse;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.PersonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DoctorPatientServiceImplTest {

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private PersonRepository personRepository;

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    private DoctorPatientServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DoctorPatientServiceImpl(patientRepository, personRepository, medicalRecordRepository);
    }

    @Nested
    @DisplayName("DOCPAT01_SEARCH_PATIENTS")
    class SearchPatientsTests {

        @Test
        @DisplayName("[Happy Path] Filters by keyword, gender, and birth year range and computes first_visit")
        void searchPatients_validFilters_returnsMappedPage() {
            OffsetDateTime createdAt = OffsetDateTime.parse("2026-01-10T08:00:00Z");
            Person person = Person.builder()
                    .personId(15L)
                    .fullName("Nguyễn Văn An")
                    .phoneNumber("0901234501")
                    .birthDate(LocalDate.of(1985, 1, 1))
                    .gender("Nam")
                    .streetAddress("12 Lý Thường Kiệt")
                    .communeWard("Phường Hàng Bài")
                    .provinceCity("Hà Nội")
                    .createdAt(createdAt)
                    .updatedAt(createdAt)
                    .build();
            Patient patient = Patient.builder()
                    .patientId(15L)
                    .person(person)
                    .occupation("Khac")
                    .ethnicity("Kinh")
                    .workPlace("Công ty Xây dựng Sông Đà")
                    .healthInsuranceNumber("DN4012345678901")
                    .healthInsuranceValidUntil(LocalDate.of(2027, 12, 31))
                    .emergencyContactNameAndAddress("Nguyễn Thị Lan")
                    .emergencyContactPhone("0909888701")
                    .build();

            Pageable expectedPageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "patientId"));
            when(patientRepository.searchDoctorPatients(
                    "An", "Nam", LocalDate.of(1980, 1, 1), LocalDate.of(1995, 12, 31), expectedPageable))
                    .thenReturn(new PageImpl<>(List.of(patient), expectedPageable, 1));
            when(medicalRecordRepository.findFiltered(eq(15L), isNull(), isNull(), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(MedicalRecord.builder().medicalRecordId(1L).patientId(15L).build())));

            DoctorPatientPageResponse result = service.searchPatients(1, 10, "  An ", "male", 1980, 1995);

            assertThat(result.page()).isEqualTo(1);
            assertThat(result.limit()).isEqualTo(10);
            assertThat(result.totalRecords()).isEqualTo(1L);
            assertThat(result.totalPages()).isEqualTo(1);
            assertThat(result.items()).hasSize(1);

            DoctorPatientResponse item = result.items().getFirst();
            assertThat(item.id()).isEqualTo("15");
            assertThat(item.fullName()).isEqualTo("Nguyễn Văn An");
            assertThat(item.phone()).isEqualTo("0901234501");
            assertThat(item.gender()).isEqualTo("male");
            assertThat(item.yearOfBirth()).isEqualTo(1985);
            assertThat(item.career()).isEqualTo("Khac");
            assertThat(item.ethnic()).isEqualTo("Kinh");
            assertThat(item.hamletAddress()).isEqualTo("12 Lý Thường Kiệt");
            assertThat(item.communeAddress()).isEqualTo("Phường Hàng Bài");
            assertThat(item.cityAddress()).isEqualTo("Hà Nội");
            assertThat(item.workPlace()).isEqualTo("Công ty Xây dựng Sông Đà");
            assertThat(item.healthInsuranceNumber()).isEqualTo("DN4012345678901");
            assertThat(item.healthInsuranceValidate()).isEqualTo(LocalDate.of(2027, 12, 31));
            assertThat(item.nextOfKinName()).isEqualTo("Nguyễn Thị Lan");
            assertThat(item.nextOfKinPhone()).isEqualTo("0909888701");
            assertThat(item.firstVisit()).isFalse();
            assertThat(item.createdAt()).isEqualTo(createdAt);

            verify(patientRepository).searchDoctorPatients(
                    "An", "Nam", LocalDate.of(1980, 1, 1), LocalDate.of(1995, 12, 31), expectedPageable);
        }

        @Test
        @DisplayName("[Edge Case] Self-registered patient with null birthDate, gender, phone maps safely for Mobile Zod")
        void searchPatients_nullBirthDateGenderPhone_mapsZodSafeDefaults() {
            Person person = Person.builder()
                    .personId(22L)
                    .fullName("Bệnh nhân Tự Đăng Ký")
                    .phoneNumber(null)
                    .birthDate(null)
                    .gender(null)
                    .build();
            Patient patient = Patient.builder()
                    .patientId(22L)
                    .person(person)
                    .build();

            Pageable expectedPageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "patientId"));
            when(patientRepository.searchDoctorPatients(
                    null, "OTHER", null, null, expectedPageable))
                    .thenReturn(new PageImpl<>(List.of(patient), expectedPageable, 1));
            when(medicalRecordRepository.findFiltered(eq(22L), isNull(), isNull(), any(Pageable.class)))
                    .thenReturn(Page.empty());

            DoctorPatientPageResponse result = service.searchPatients(1, 10, "   ", "other", null, null);

            DoctorPatientResponse item = result.items().getFirst();
            assertThat(item.id()).isEqualTo("22");
            assertThat(item.phone()).isEmpty();
            assertThat(item.gender()).isEqualTo("other");
            assertThat(item.yearOfBirth()).isZero();
            assertThat(item.workPlace()).isNull();
            assertThat(item.firstVisit()).isTrue();
        }

        @Test
        @DisplayName("[Happy Path] Exact birth year and female/all gender filters query repository accurately")
        void searchPatients_exactYearAndGenderAll_passesNormalizedArgs() {
            Pageable expectedPageable = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "patientId"));
            when(patientRepository.searchDoctorPatients(
                    isNull(), isNull(), eq(LocalDate.of(1990, 1, 1)), eq(LocalDate.of(1990, 12, 31)), eq(expectedPageable)))
                    .thenReturn(Page.empty(expectedPageable));

            DoctorPatientPageResponse result = service.searchPatients(2, 5, null, "all", 1990, 1990);

            assertThat(result.items()).isEmpty();
            assertThat(result.page()).isEqualTo(2);
            assertThat(result.limit()).isEqualTo(5);
            verify(patientRepository).searchDoctorPatients(
                    isNull(), isNull(), eq(LocalDate.of(1990, 1, 1)), eq(LocalDate.of(1990, 12, 31)), eq(expectedPageable));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid pagination, birth year range, or gender throws 2003")
        void searchPatients_invalidParameters_throwsInvalidParameterValue() {
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.searchPatients(0, 10, null, null, null, null));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.searchPatients(1, 0, null, null, null, null));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.searchPatients(1, 101, null, null, null, null));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.searchPatients(1, 10, null, null, 2000, 1990));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.searchPatients(1, 10, null, "invalid_gender", null, null));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.searchPatients(1, 10, null, null, 0, null));
        }
    }

    @Nested
    @DisplayName("DOCPAT02_CREATE_PATIENT")
    class CreatePatientTests {

        private CreateDoctorPatientRequest validRequest(String gender, String career) {
            return new CreateDoctorPatientRequest(
                    " Nguyễn Văn An ",
                    " 0901234501 ",
                    null,
                    gender,
                    1985,
                    career,
                    " Kinh ",
                    " 12 Lý Thường Kiệt ",
                    " Phường Hàng Bài ",
                    " Hà Nội ",
                    " Công ty Xây dựng Sông Đà ",
                    " DN4012345678901 ",
                    " 2027-12-31 ",
                    " Nguyễn Thị Lan ",
                    " 0909888701 ",
                    true);
        }

        private void stubSuccessfulSave(long generatedId) {
            when(personRepository.saveAndFlush(any(Person.class))).thenAnswer(invocation -> {
                Person saved = invocation.getArgument(0);
                saved.setPersonId(generatedId);
                return saved;
            });
            when(patientRepository.saveAndFlush(any(Patient.class))).thenAnswer(invocation -> {
                Patient saved = invocation.getArgument(0);
                saved.setPatientId(saved.getPerson().getPersonId());
                return saved;
            });
        }

        @Test
        @DisplayName("[Happy Path] Free-text career maps to Khac, birthDate uses Jan 1, and work_place persists trimmed value")
        void createPatient_freeTextCareer_createsPersonAndPatient() {
            when(patientRepository.existsByPerson_PhoneNumber("0901234501")).thenReturn(false);
            when(patientRepository.existsByHealthInsuranceNumberIgnoreCase("DN4012345678901")).thenReturn(false);
            stubSuccessfulSave(30L);

            DoctorPatientResponse response = service.createPatient(validRequest("male", "Kỹ sư xây dựng"));

            ArgumentCaptor<Person> personCaptor = ArgumentCaptor.forClass(Person.class);
            verify(personRepository).saveAndFlush(personCaptor.capture());
            Person savedPerson = personCaptor.getValue();
            assertThat(savedPerson.getFullName()).isEqualTo("Nguyễn Văn An");
            assertThat(savedPerson.getPhoneNumber()).isEqualTo("0901234501");
            assertThat(savedPerson.getBirthDate()).isEqualTo(LocalDate.of(1985, 1, 1));
            assertThat(savedPerson.getGender()).isEqualTo("Nam");
            assertThat(savedPerson.getStreetAddress()).isEqualTo("12 Lý Thường Kiệt");
            assertThat(savedPerson.getCommuneWard()).isEqualTo("Phường Hàng Bài");
            assertThat(savedPerson.getProvinceCity()).isEqualTo("Hà Nội");

            ArgumentCaptor<Patient> patientCaptor = ArgumentCaptor.forClass(Patient.class);
            verify(patientRepository).saveAndFlush(patientCaptor.capture());
            Patient savedPatient = patientCaptor.getValue();
            assertThat(savedPatient.getOccupation()).isEqualTo("Khac");
            assertThat(savedPatient.getEthnicity()).isEqualTo("Kinh");
            assertThat(savedPatient.getWorkPlace()).isEqualTo("Công ty Xây dựng Sông Đà");
            assertThat(savedPatient.getHealthInsuranceNumber()).isEqualTo("DN4012345678901");
            assertThat(savedPatient.getHealthInsuranceValidUntil()).isEqualTo(LocalDate.of(2027, 12, 31));
            assertThat(savedPatient.getEmergencyContactNameAndAddress()).isEqualTo("Nguyễn Thị Lan");
            assertThat(savedPatient.getEmergencyContactPhone()).isEqualTo("0909888701");

            assertThat(response.id()).isEqualTo("30");
            assertThat(response.gender()).isEqualTo("male");
            assertThat(response.yearOfBirth()).isEqualTo(1985);
            assertThat(response.career()).isEqualTo("Khac");
            assertThat(response.workPlace()).isEqualTo("Công ty Xây dựng Sông Đà");
            assertThat(response.firstVisit()).isTrue();
            assertThat(response.createdAt()).isNotNull();
        }

        @Test
        @DisplayName("[Happy Path] Normalizes standard careers and female/other genders to DB CHECK values")
        void createPatient_careerAndGenderVariants_normalizeCorrectly() {
            when(patientRepository.existsByPerson_PhoneNumber(any())).thenReturn(false);
            when(patientRepository.existsByHealthInsuranceNumberIgnoreCase(any())).thenReturn(false);
            stubSuccessfulSave(31L);

            assertThat(service.createPatient(validRequest("female", "Công nhân")).career()).isEqualTo("Cong nhan");
            assertThat(service.createPatient(validRequest("female", "Nông dân")).career()).isEqualTo("Nong dan");
            assertThat(service.createPatient(validRequest("other", "Sinh viên")).career()).isEqualTo("Hoc sinh - Sinh vien");
            assertThat(service.createPatient(validRequest("other", "Cán bộ công chức")).career()).isEqualTo("Can bo cong chuc");

            DoctorPatientResponse otherResponse = service.createPatient(validRequest("other", "   "));
            assertThat(otherResponse.gender()).isEqualTo("other");
            assertThat(otherResponse.career()).isNull();
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid phone or next_of_kin_phone throws 2004")
        void createPatient_invalidPhoneFormat_throws2004() {
            assertError(ErrorCode.INVALID_PHONE_NUMBER_FORMAT, () -> service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test", "1234567890", null, "male", 1990,
                            null, null, null, null, null, null, null, null, null, null, null)));

            assertError(ErrorCode.INVALID_PHONE_NUMBER_FORMAT, () -> service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test", "0901234501", null, "male", 1990,
                            null, null, null, null, null, null, null, null, "Lan", "09012", null)));

            verify(personRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Future birth year, invalid year, or malformed BHYT date throws 2003")
        void createPatient_invalidYearOrDate_throws2003() {
            int futureYear = LocalDate.now().getYear() + 1;
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test", "0901234501", null, "male", futureYear,
                            null, null, null, null, null, null, null, null, null, null, null)));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test", "0901234501", null, "male", 1899,
                            null, null, null, null, null, null, null, null, null, null, null)));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test", "0901234501", null, "male", 1990,
                            null, null, null, null, null, null, "DN401", "31/12/2027", null, null, null)));

            verify(personRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate phone or duplicate BHYT throws SLIDE_CONFLICT 1010")
        void createPatient_duplicatePhoneOrBhyt_throws1010() {
            when(patientRepository.existsByPerson_PhoneNumber("0901234501")).thenReturn(true);
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.createPatient(validRequest("male", null)));

            when(patientRepository.existsByPerson_PhoneNumber("0901234501")).thenReturn(false);
            when(patientRepository.existsByHealthInsuranceNumberIgnoreCase("DN4012345678901")).thenReturn(true);
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.createPatient(validRequest("male", null)));

            verify(personRepository, never()).saveAndFlush(any());
            verify(patientRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] work_place over 255 chars throws 2003")
        void createPatient_workPlaceOver255Chars_throws2003() {
            String tooLongWorkPlace = "W".repeat(256);
            assertError(ErrorCode.INVALID_PARAMETER_VALUE, () -> service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test", "0901234501", null, "male", 1990,
                            null, null, null, null, null, tooLongWorkPlace,
                            null, null, null, null, null)));

            verify(personRepository, never()).saveAndFlush(any());
            verify(patientRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Alternate Path] Null or blank work_place normalizes to null")
        void createPatient_nullOrBlankWorkPlace_normalizesToNull() {
            when(patientRepository.existsByPerson_PhoneNumber(any())).thenReturn(false);
            stubSuccessfulSave(32L);

            DoctorPatientResponse nullWorkPlaceResponse = service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test Null", "0901234502", null, "male", 1990,
                            null, null, null, null, null, null,
                            null, null, null, null, null));
            assertThat(nullWorkPlaceResponse.workPlace()).isNull();

            DoctorPatientResponse blankWorkPlaceResponse = service.createPatient(
                    new CreateDoctorPatientRequest(
                            "Test Blank", "0901234503", null, "female", 1992,
                            null, null, null, null, null, "   ",
                            null, null, null, null, null));
            assertThat(blankWorkPlaceResponse.workPlace()).isNull();
        }
    }

    private static void assertError(
            ErrorCode expected,
            org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(expected));
    }
}
