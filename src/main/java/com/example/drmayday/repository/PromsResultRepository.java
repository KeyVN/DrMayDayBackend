package com.example.drmayday.repository;

import com.example.drmayday.entity.PromsResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PromsResultRepository extends JpaRepository<PromsResult, Long> {

    Optional<PromsResult> findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(Long chronicVisitId);
}
