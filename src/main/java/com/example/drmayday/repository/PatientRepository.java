package com.example.drmayday.repository;

import com.example.drmayday.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface PatientRepository extends JpaRepository<Patient, Long> {
    boolean existsByHisCode(String hisCode);

    boolean existsByHisCodeAndPatientIdNot(String hisCode, Long patientId);

    boolean existsByPerson_PhoneNumber(String phoneNumber);

    boolean existsByHealthInsuranceNumberIgnoreCase(String healthInsuranceNumber);

    @Query(value = """
            SELECT pt FROM Patient pt
            JOIN FETCH pt.person p
            WHERE (:keyword IS NULL
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR p.phoneNumber LIKE CONCAT('%', CAST(:keyword AS string), '%')
                OR LOWER(pt.hisCode) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
              AND (:occupation IS NULL OR pt.occupation = :occupation)
            """,
            countQuery = """
            SELECT COUNT(pt) FROM Patient pt
            JOIN pt.person p
            WHERE (:keyword IS NULL
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR p.phoneNumber LIKE CONCAT('%', CAST(:keyword AS string), '%')
                OR LOWER(pt.hisCode) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
              AND (:occupation IS NULL OR pt.occupation = :occupation)
            """)
    Page<Patient> searchAdminPatients(
            @Param("keyword") String keyword,
            @Param("occupation") String occupation,
            Pageable pageable);

    default Page<Patient> searchDoctorPatients(
            String keyword,
            String gender,
            LocalDate minBirthDate,
            LocalDate maxBirthDate,
            Pageable pageable) {
        return searchDoctorPatientsTyped(
                keyword,
                gender,
                minBirthDate != null,
                minBirthDate != null ? minBirthDate : LocalDate.of(1, 1, 1),
                maxBirthDate != null,
                maxBirthDate != null ? maxBirthDate : LocalDate.of(9999, 12, 31),
                pageable);
    }

    @Query(value = """
            SELECT pt FROM Patient pt
            JOIN FETCH pt.person p
            WHERE (:keyword IS NULL
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR p.phoneNumber LIKE CONCAT('%', CAST(:keyword AS string), '%')
                OR LOWER(pt.healthInsuranceNumber) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR LOWER(pt.hisCode) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
              AND (:gender IS NULL
                OR (:gender = 'OTHER' AND p.gender IS NULL)
                OR (:gender <> 'OTHER' AND p.gender = :gender))
              AND (:applyMinBirthDate = false OR p.birthDate >= :minBirthDate)
              AND (:applyMaxBirthDate = false OR p.birthDate <= :maxBirthDate)
            """,
            countQuery = """
            SELECT COUNT(pt) FROM Patient pt
            JOIN pt.person p
            WHERE (:keyword IS NULL
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR p.phoneNumber LIKE CONCAT('%', CAST(:keyword AS string), '%')
                OR LOWER(pt.healthInsuranceNumber) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR LOWER(pt.hisCode) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
              AND (:gender IS NULL
                OR (:gender = 'OTHER' AND p.gender IS NULL)
                OR (:gender <> 'OTHER' AND p.gender = :gender))
              AND (:applyMinBirthDate = false OR p.birthDate >= :minBirthDate)
              AND (:applyMaxBirthDate = false OR p.birthDate <= :maxBirthDate)
            """)
    Page<Patient> searchDoctorPatientsTyped(
            @Param("keyword") String keyword,
            @Param("gender") String gender,
            @Param("applyMinBirthDate") boolean applyMinBirthDate,
            @Param("minBirthDate") LocalDate minBirthDate,
            @Param("applyMaxBirthDate") boolean applyMaxBirthDate,
            @Param("maxBirthDate") LocalDate maxBirthDate,
            Pageable pageable);
}
