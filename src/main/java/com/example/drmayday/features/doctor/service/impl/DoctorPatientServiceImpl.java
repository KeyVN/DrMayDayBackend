package com.example.drmayday.features.doctor.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.features.doctor.dto.CreateDoctorPatientRequest;
import com.example.drmayday.features.doctor.dto.DoctorPatientPageResponse;
import com.example.drmayday.features.doctor.dto.DoctorPatientResponse;
import com.example.drmayday.features.doctor.service.DoctorPatientService;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.PersonRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class DoctorPatientServiceImpl implements DoctorPatientService {

    private static final int MAX_PAGE_LIMIT = 100;
    private static final int MIN_QUERY_BIRTH_YEAR = 1;
    private static final int MAX_QUERY_BIRTH_YEAR = 9999;
    private static final int MIN_CREATE_BIRTH_YEAR = 1900;
    private static final Pattern PHONE_PATTERN = Pattern.compile("^0[0-9]{9}$");
    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{M}+");

    private final PatientRepository patientRepository;
    private final PersonRepository personRepository;
    private final MedicalRecordRepository medicalRecordRepository;

    public DoctorPatientServiceImpl(
            PatientRepository patientRepository,
            PersonRepository personRepository,
            MedicalRecordRepository medicalRecordRepository) {
        this.patientRepository = patientRepository;
        this.personRepository = personRepository;
        this.medicalRecordRepository = medicalRecordRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DoctorPatientPageResponse searchPatients(
            int page,
            int limit,
            String keyword,
            String gender,
            Integer minYear,
            Integer maxYear) {
        if (page < 1 || limit < 1 || limit > MAX_PAGE_LIMIT) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tham số phân trang page/limit không hợp lệ");
        }
        validateYearRange(minYear, maxYear);

        String normalizedKeyword = trimToNull(keyword);
        String dbGenderFilter = mapFilterGenderToDb(gender);
        LocalDate minBirthDate = minYear != null ? LocalDate.of(minYear, 1, 1) : null;
        LocalDate maxBirthDate = maxYear != null ? LocalDate.of(maxYear, 12, 31) : null;

        Pageable pageable = PageRequest.of(page - 1, limit, Sort.by(Sort.Direction.DESC, "patientId"));
        Page<Patient> patientPage = patientRepository.searchDoctorPatients(
                normalizedKeyword,
                dbGenderFilter,
                minBirthDate,
                maxBirthDate,
                pageable);

        List<DoctorPatientResponse> items = patientPage.getContent().stream()
                .map(patient -> toResponse(patient, isFirstVisit(patient.getPatientId())))
                .toList();

        return new DoctorPatientPageResponse(
                items,
                page,
                limit,
                patientPage.getTotalElements(),
                patientPage.getTotalPages());
    }

    @Override
    @Transactional
    public DoctorPatientResponse createPatient(CreateDoctorPatientRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String fullName = requireNonBlank(request.fullName(), 150, "Họ tên không hợp lệ");
        String phone = requirePhone(request.phone());
        Integer yearOfBirth = request.yearOfBirth();
        if (yearOfBirth == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        int currentYear = LocalDate.now().getYear();
        if (yearOfBirth < MIN_CREATE_BIRTH_YEAR || yearOfBirth > currentYear) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Năm sinh không hợp lệ");
        }

        String dbGender = mapCreateGenderToDb(request.gender());
        String career = normalizeCareer(request.career());
        String ethnic = trimAndCheckMaxLength(request.ethnic(), 50, "Dân tộc không được vượt quá 50 ký tự");
        String streetAddress = trimAndCheckMaxLength(request.hamletAddress(), 255, "Địa chỉ xóm/thôn không được vượt quá 255 ký tự");
        String communeWard = trimAndCheckMaxLength(request.communeAddress(), 100, "Địa chỉ xã/phường không được vượt quá 100 ký tự");
        String provinceCity = trimAndCheckMaxLength(request.cityAddress(), 100, "Địa chỉ tỉnh/thành phố không được vượt quá 100 ký tự");
        String workPlace = trimAndCheckMaxLength(request.workPlace(), 255, "Nơi làm việc không được vượt quá 255 ký tự");
        String healthInsuranceNumber = trimAndCheckMaxLength(request.healthInsuranceNumber(), 30, "Số thẻ BHYT không được vượt quá 30 ký tự");
        LocalDate healthInsuranceValidUntil = parseOptionalDate(request.healthInsuranceValidate());
        String nextOfKinName = trimToNull(request.nextOfKinName());
        String nextOfKinPhone = validateOptionalPhone(request.nextOfKinPhone());

        if (patientRepository.existsByPerson_PhoneNumber(phone)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Số điện thoại bệnh nhân đã tồn tại trong hệ thống");
        }
        if (healthInsuranceNumber != null
                && patientRepository.existsByHealthInsuranceNumberIgnoreCase(healthInsuranceNumber)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Số thẻ BHYT đã tồn tại trong hệ thống");
        }

        OffsetDateTime now = OffsetDateTime.now();
        Person savedPerson = personRepository.saveAndFlush(Person.builder()
                .fullName(fullName)
                .birthDate(LocalDate.of(yearOfBirth, 1, 1))
                .gender(dbGender)
                .phoneNumber(phone)
                .streetAddress(streetAddress)
                .communeWard(communeWard)
                .provinceCity(provinceCity)
                .createdAt(now)
                .updatedAt(now)
                .build());

        Patient savedPatient = patientRepository.saveAndFlush(Patient.builder()
                .person(savedPerson)
                .occupation(career)
                .ethnicity(ethnic)
                .workPlace(workPlace)
                .healthInsuranceNumber(healthInsuranceNumber)
                .healthInsuranceValidUntil(healthInsuranceValidUntil)
                .emergencyContactNameAndAddress(nextOfKinName)
                .emergencyContactPhone(nextOfKinPhone)
                .build());
        if (savedPatient.getPatientId() == null) {
            savedPatient.setPatientId(savedPerson.getPersonId());
        }

        return toResponse(savedPatient, isFirstVisit(savedPatient.getPatientId()));
    }

    private void validateYearRange(Integer minYear, Integer maxYear) {
        if (minYear != null && (minYear < MIN_QUERY_BIRTH_YEAR || minYear > MAX_QUERY_BIRTH_YEAR)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Năm sinh tối thiểu không hợp lệ");
        }
        if (maxYear != null && (maxYear < MIN_QUERY_BIRTH_YEAR || maxYear > MAX_QUERY_BIRTH_YEAR)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Năm sinh tối đa không hợp lệ");
        }
        if (minYear != null && maxYear != null && minYear > maxYear) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Năm sinh từ không được lớn hơn năm sinh đến");
        }
    }

    private String mapFilterGenderToDb(String rawGender) {
        String normalized = trimToNull(rawGender);
        if (normalized == null) {
            return null;
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "all" -> null;
            case "male" -> "Nam";
            case "female" -> "Nu";
            case "other" -> "OTHER";
            default -> throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Giá trị lọc giới tính không hợp lệ");
        };
    }

    private String mapCreateGenderToDb(String rawGender) {
        String normalized = trimToNull(rawGender);
        if (normalized == null) {
            return null;
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "male" -> "Nam";
            case "female" -> "Nu";
            case "other" -> null;
            default -> throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Giới tính không hợp lệ");
        };
    }

    private String requireNonBlank(String value, int maxLength, String lengthMessage) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        if (trimmed.length() > maxLength) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, lengthMessage);
        }
        return trimmed;
    }

    private String requirePhone(String rawPhone) {
        String phone = trimToNull(rawPhone);
        if (phone == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new AppException(ErrorCode.INVALID_PHONE_NUMBER_FORMAT);
        }
        return phone;
    }

    private String validateOptionalPhone(String rawPhone) {
        String phone = trimToNull(rawPhone);
        if (phone == null) {
            return null;
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new AppException(ErrorCode.INVALID_PHONE_NUMBER_FORMAT);
        }
        return phone;
    }

    private String trimAndCheckMaxLength(String value, int maxLength, String errorMessage) {
        String trimmed = trimToNull(value);
        if (trimmed != null && trimmed.length() > maxLength) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, errorMessage);
        }
        return trimmed;
    }

    private LocalDate parseOptionalDate(String rawDate) {
        String trimmed = trimToNull(rawDate);
        if (trimmed == null) {
            return null;
        }
        try {
            return LocalDate.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Hạn thẻ BHYT phải theo định dạng YYYY-MM-DD");
        }
    }

    private String normalizeCareer(String rawCareer) {
        String trimmed = trimToNull(rawCareer);
        if (trimmed == null) {
            return null;
        }
        String normalized = stripVietnameseAccents(trimmed)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[/_]+", " ")
                .replaceAll("\\s*-\\s*", " - ")
                .replaceAll("\\s+", " ")
                .trim();
        return switch (normalized) {
            case "cong nhan" -> "Cong nhan";
            case "nong dan" -> "Nong dan";
            case "hoc sinh - sinh vien", "hoc sinh sinh vien", "hoc sinh", "sinh vien" -> "Hoc sinh - Sinh vien";
            case "can bo cong chuc", "can bo", "cong chuc" -> "Can bo cong chuc";
            default -> "Khac";
        };
    }

    private String stripVietnameseAccents(String input) {
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return DIACRITICS_PATTERN.matcher(decomposed).replaceAll("")
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    private boolean isFirstVisit(Long patientId) {
        if (patientId == null) {
            return true;
        }
        Page<MedicalRecord> records = medicalRecordRepository.findFiltered(
                patientId, null, null, PageRequest.of(0, 1));
        return records == null || records.isEmpty();
    }

    private DoctorPatientResponse toResponse(Patient patient, boolean firstVisit) {
        Person person = patient.getPerson();
        String id = String.valueOf(patient.getPatientId());
        String fullName = person != null && person.getFullName() != null ? person.getFullName() : "";
        String phone = person != null && person.getPhoneNumber() != null ? person.getPhoneNumber() : "";
        String slideGender = mapDbGenderToSlide(person != null ? person.getGender() : null);
        int yearOfBirth = person != null && person.getBirthDate() != null ? person.getBirthDate().getYear() : 0;

        return new DoctorPatientResponse(
                id,
                fullName,
                phone,
                slideGender,
                yearOfBirth,
                patient.getOccupation(),
                patient.getEthnicity(),
                person != null ? person.getStreetAddress() : null,
                person != null ? person.getCommuneWard() : null,
                person != null ? person.getProvinceCity() : null,
                patient.getWorkPlace(),
                patient.getHealthInsuranceNumber(),
                patient.getHealthInsuranceValidUntil(),
                patient.getEmergencyContactNameAndAddress(),
                patient.getEmergencyContactPhone(),
                firstVisit,
                person != null ? person.getCreatedAt() : null);
    }

    private String mapDbGenderToSlide(String dbGender) {
        if (dbGender == null) {
            return "other";
        }
        String normalized = dbGender.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "nam" -> "male";
            case "nu" -> "female";
            default -> "other";
        };
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
