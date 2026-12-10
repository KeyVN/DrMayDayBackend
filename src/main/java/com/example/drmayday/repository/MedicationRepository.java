package com.example.drmayday.repository;

import com.example.drmayday.entity.Medication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MedicationRepository extends JpaRepository<Medication, String> {

    List<Medication> findAllByOrderByMedicationIdAsc();

    List<Medication> findByTreatmentGroupOrderByMedicationIdAsc(String treatmentGroup);
}
