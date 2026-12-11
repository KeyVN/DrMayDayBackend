package com.example.drmayday.repository;

import com.example.drmayday.entity.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByBranchId(Long branchId);

    boolean existsByBranchIdAndNameIgnoreCase(Long branchId, String name);

    boolean existsByBranchIdAndNameIgnoreCaseAndDepartmentIdNot(Long branchId, String name, Long departmentId);

    @Query("""
            SELECT d FROM Department d
            WHERE d.branchId = :branchId
              AND (:active IS NULL OR d.active = :active)
              AND (:keyword IS NULL
                   OR LOWER(d.name) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                   OR LOWER(COALESCE(d.description, '')) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
            """)
    Page<Department> searchDepartments(
            @Param("branchId") Long branchId,
            @Param("active") Boolean active,
            @Param("keyword") String keyword,
            Pageable pageable);
}
