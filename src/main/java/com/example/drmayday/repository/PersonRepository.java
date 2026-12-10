package com.example.drmayday.repository;

import com.example.drmayday.entity.Person;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PersonRepository extends JpaRepository<Person, Long> {
    Optional<Person> findByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumber(String phoneNumber);

    Optional<Person> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            SELECT p FROM Person p
            WHERE (:keyword IS NULL
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
                OR p.phoneNumber LIKE CONCAT('%', CAST(:keyword AS string), '%'))
            """)
    Page<Person> searchAdminPersons(@Param("keyword") String keyword, Pageable pageable);
}
