package com.example.drmayday.repository;

import com.example.drmayday.entity.UserAccount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    /**
     * Load the account's person and role together with the account. Callers of
     * this lookup use both associations after the repository transaction has
     * ended (for example, profile/admin flows), so leaving them lazy here can
     * cause LazyInitializationException.
     */
    @EntityGraph(attributePaths = {"person", "role"})
    Optional<UserAccount> findByUsername(String username);

    @EntityGraph(attributePaths = {"person", "role"})
    Optional<UserAccount> findByUsernameIgnoreCase(String username);

    @EntityGraph(attributePaths = {"person", "role"})
    Optional<UserAccount> findByPerson_PhoneNumber(String phoneNumber);

    @EntityGraph(attributePaths = {"person", "role"})
    List<UserAccount> findAllByPerson_PhoneNumber(String phoneNumber);

    @EntityGraph(attributePaths = {"person", "role"})
    Optional<UserAccount> findByPerson_EmailIgnoreCase(String email);

    boolean existsByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndAccountIdNot(String username, Long accountId);

    boolean existsByPerson_PersonId(Long personId);

    @EntityGraph(attributePaths = {"person", "role"})
    Optional<UserAccount> findByPerson_PersonId(Long personId);

    @EntityGraph(attributePaths = {"person", "role"})
    List<UserAccount> findByPerson_PersonIdIn(Collection<Long> personIds);

    long countByRole_NameIgnoreCaseAndActiveTrueAndAccountIdNot(String roleName, Long accountId);

    @Override
    @EntityGraph(attributePaths = {"person", "role"})
    Optional<UserAccount> findById(Long accountId);

    @Query(value = """
            SELECT u FROM UserAccount u
            JOIN FETCH u.person p
            JOIN FETCH u.role r
            WHERE (:keyword IS NULL
                OR LOWER(u.username) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR p.phoneNumber LIKE CONCAT('%', CAST(:keyword AS string), '%'))
              AND (:roleId IS NULL OR r.roleId = :roleId)
              AND (:active IS NULL OR u.active = :active)
            """,
            countQuery = """
            SELECT COUNT(u) FROM UserAccount u
            JOIN u.person p
            JOIN u.role r
            WHERE (:keyword IS NULL
                OR LOWER(u.username) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR p.phoneNumber LIKE CONCAT('%', CAST(:keyword AS string), '%'))
              AND (:roleId IS NULL OR r.roleId = :roleId)
              AND (:active IS NULL OR u.active = :active)
            """)
    Page<UserAccount> searchAdminUsers(
            @Param("keyword") String keyword,
            @Param("roleId") Long roleId,
            @Param("active") Boolean active,
            Pageable pageable);

}
