package com.example.drmayday.repository;

import com.example.drmayday.entity.ChronicVisit;
import org.hibernate.annotations.ColumnTransformer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PostgreSQL + Hibernate 7 JPA compatibility guards")
class PostgresJpaCompatibilityTest {

    private static final List<Class<?>> REPOSITORIES_WITH_NULLABLE_SEARCH = List.of(
            BranchRepository.class,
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
