package com.example.drmayday.repository;

import com.example.drmayday.entity.Branch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BranchRepository extends JpaRepository<Branch, Long> {
    Optional<Branch> findFirstByOrderByBranchIdAsc();

    @Query("""
            SELECT b FROM Branch b
            WHERE (:active IS NULL OR b.active = :active)
              AND (:keyword IS NULL
                   OR LOWER(b.name) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                   OR LOWER(b.address) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
            """)
    Page<Branch> searchBranches(
            @Param("active") Boolean active,
            @Param("keyword") String keyword,
            Pageable pageable);
}
