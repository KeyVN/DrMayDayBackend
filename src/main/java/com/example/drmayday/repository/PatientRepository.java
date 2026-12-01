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
              AND (:minBirthDate IS NULL OR p.birthDate >= :minBirthDate)
              AND (:maxBirthDate IS NULL OR p.birthDate <= :maxBirthDate)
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
              AND (:minBirthDate IS NULL OR p.birthDate >= :minBirthDate)
              AND (:maxBirthDate IS NULL OR p.birthDate <= :maxBirthDate)
            """)
    Page<Patient> searchDoctorPatients(
            @Param("keyword") String keyword,
            @Param("gender") String gender,
            @Param("minBirthDate") LocalDate minBirthDate,
            @Param("maxBirthDate") LocalDate maxBirthDate,
            Pageable pageable);
}
