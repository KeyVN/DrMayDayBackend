package com.example.drmayday.repository;

import com.example.drmayday.entity.Permission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PermissionRepository extends JpaRepository<Permission, Long> {
    Optional<Permission> findByName(String name);

    boolean existsByName(String name);

    @Query("""
            SELECT permission FROM Permission permission
            WHERE (:permissionGroup IS NULL OR LOWER(permission.permissionGroup) = LOWER(:permissionGroup))
              AND (:keyword IS NULL
                   OR LOWER(permission.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(permission.description, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Permission> searchPermissions(
            @Param("permissionGroup") String permissionGroup,
            @Param("keyword") String keyword,
            Pageable pageable);
}
