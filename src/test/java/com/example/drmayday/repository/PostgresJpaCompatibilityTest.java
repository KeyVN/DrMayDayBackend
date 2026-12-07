package com.example.drmayday.repository;

import com.example.drmayday.entity.ChronicVisit;
import org.hibernate.annotations.ColumnTransformer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("PostgreSQL + Hibernate 7 JPA compatibility guards")
class PostgresJpaCompatibilityTest {

    private static final List<Class<?>> REPOSITORIES_WITH_NULLABLE_SEARCH = List.of(
            BranchRepository.class,
            DailyUasLogRepository.class,
            EmployeeRepository.class,
            MedicalRecordRepository.class,
            PatientRepository.class,
            PermissionRepository.class,
            PersonRepository.class,
            RoleRepository.class,
            UserAccountRepository.class
    );

    @Test
    @DisplayName("Nullable search parameters in JPQL CONCAT/LOWER must be explicitly CAST AS string to prevent lower(bytea) on PostgreSQL")
    void nullableSearchQueriesCastParametersAsString() {
        for (Class<?> repo : REPOSITORIES_WITH_NULLABLE_SEARCH) {
            for (Method method : repo.getDeclaredMethods()) {
                Query query = method.getAnnotation(Query.class);
                if (query == null) {
                    continue;
                }
                for (String jpql : List.of(query.value(), query.countQuery())) {
                    if (jpql == null || jpql.isBlank()) {
                        continue;
                    }
                    assertThat(jpql)
                            .as("%s#%s must cast :keyword as string inside CONCAT", repo.getSimpleName(), method.getName())
                            .doesNotContain("CONCAT('%', :keyword, '%')")
                            .doesNotContain("CONCAT('%', :patientKeyword, '%')")
                            .doesNotContain("LOWER(:permissionGroup)");
                }
            }
        }
    }

    @Test
    @DisplayName("LocalDate JPQL filters must not use untyped ':param IS NULL' predicates on PostgreSQL")
    void localDateFiltersDoNotUseUntypedIsNullInJpql() {
        for (Class<?> repo : List.of(PatientRepository.class, DailyUasLogRepository.class)) {
            for (Method method : repo.getDeclaredMethods()) {
                Query query = method.getAnnotation(Query.class);
                if (query == null) {
                    continue;
                }
                for (String jpql : List.of(query.value(), query.countQuery())) {
                    if (jpql == null || jpql.isBlank()) {
                        continue;
                    }
                    assertThat(jpql)
                            .as("%s#%s must guard LocalDate params via non-null boolean flag", repo.getSimpleName(), method.getName())
                            .doesNotContain(":minBirthDate IS NULL")
                            .doesNotContain(":maxBirthDate IS NULL")
                            .doesNotContain(":fromDate IS NULL")
                            .doesNotContain(":toDate IS NULL");
                }
            }
        }
    }

    @Test
    @DisplayName("PatientRepository and DailyUasLogRepository default methods pass non-null sentinel LocalDates and accurate boolean flags")
    void defaultDateFilterDelegatesPassTypedBooleanFlagsAndSentinels() {
        PatientRepository patientRepo = mock(PatientRepository.class, CALLS_REAL_METHODS);
        Pageable pageable = PageRequest.of(0, 10);
        when(patientRepo.searchDoctorPatientsTyped(null, null, false, LocalDate.of(1, 1, 1), false, LocalDate.of(9999, 12, 31), pageable))
                .thenReturn(Page.empty());
        patientRepo.searchDoctorPatients(null, null, null, null, pageable);
        verify(patientRepo).searchDoctorPatientsTyped(
                null, null, false, LocalDate.of(1, 1, 1), false, LocalDate.of(9999, 12, 31), pageable);

        LocalDate min = LocalDate.of(1970, 1, 1);
        LocalDate max = LocalDate.of(2010, 12, 31);
        when(patientRepo.searchDoctorPatientsTyped("QA", "Nam", true, min, true, max, pageable))
                .thenReturn(Page.empty());
        patientRepo.searchDoctorPatients("QA", "Nam", min, max, pageable);
        verify(patientRepo).searchDoctorPatientsTyped("QA", "Nam", true, min, true, max, pageable);

        DailyUasLogRepository uasRepo = mock(DailyUasLogRepository.class, CALLS_REAL_METHODS);
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 7);
        when(uasRepo.findSlideHistoryFilteredTyped(3L, 2L, true, from, true, to)).thenReturn(List.of());
        uasRepo.findSlideHistoryFiltered(3L, 2L, from, to);
        verify(uasRepo).findSlideHistoryFilteredTyped(3L, 2L, true, from, true, to);
    }

    @Test
    @DisplayName("ChronicVisit PostgreSQL enum columns must declare @ColumnTransformer CAST writes")
    void chronicVisitEnumColumnsDeclareColumnTransformer() throws NoSuchFieldException {
        Field withMed = ChronicVisit.class.getDeclaredField("angioedemaDurationWithMedication");
        Field withoutMed = ChronicVisit.class.getDeclaredField("angioedemaDurationWithoutMedication");

        ColumnTransformer withMedTx = withMed.getAnnotation(ColumnTransformer.class);
        ColumnTransformer withoutMedTx = withoutMed.getAnnotation(ColumnTransformer.class);

        assertThat(withMedTx).isNotNull();
        assertThat(withMedTx.write()).isEqualTo("CAST(? AS thoi_gian_ton_tai_phu_mach_co_dung_thuoc_enum)");
        assertThat(withoutMedTx).isNotNull();
        assertThat(withoutMedTx.write()).isEqualTo("CAST(? AS thoi_gian_ton_tai_phu_mach_khong_dung_thuoc_enum)");
    }
}
