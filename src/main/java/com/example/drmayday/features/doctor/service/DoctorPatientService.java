package com.example.drmayday.features.doctor.service;

import com.example.drmayday.features.doctor.dto.CreateDoctorPatientRequest;
import com.example.drmayday.features.doctor.dto.DoctorPatientPageResponse;
import com.example.drmayday.features.doctor.dto.DoctorPatientResponse;

public interface DoctorPatientService {

    DoctorPatientPageResponse searchPatients(
            int page,
            int limit,
            String keyword,
            String gender,
            Integer minYear,
            Integer maxYear);

    DoctorPatientResponse createPatient(CreateDoctorPatientRequest request);
}
