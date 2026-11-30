package com.example.drmayday.features.doctor.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.doctor.dto.CreateDoctorPatientRequest;
import com.example.drmayday.features.doctor.dto.DoctorPatientPageResponse;
import com.example.drmayday.features.doctor.dto.DoctorPatientResponse;
import com.example.drmayday.features.doctor.service.DoctorPatientService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctor/patients")
@PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
public class DoctorPatientController {

    private final DoctorPatientService doctorPatientService;

    public DoctorPatientController(DoctorPatientService doctorPatientService) {
        this.doctorPatientService = doctorPatientService;
    }

    /** DOCPAT01 - Searches doctor patients with keyword, gender, birth year filter, and 1-based pagination. */
    @GetMapping
    public ResponseEntity<BaseResponse<DoctorPatientPageResponse>> searchPatients(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "limit", defaultValue = "10") int limit,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "gender", required = false) String gender,
            @RequestParam(name = "min_year", required = false) Integer minYear,
            @RequestParam(name = "max_year", required = false) Integer maxYear) {
        return ResponseEntity.ok(BaseResponse.ok(
                doctorPatientService.searchPatients(page, limit, keyword, gender, minYear, maxYear)));
    }

    /** DOCPAT02 - Creates a new patient profile (Person + Patient) for doctor reception. */
    @PostMapping
    public ResponseEntity<BaseResponse<DoctorPatientResponse>> createPatient(
            @Valid @RequestBody CreateDoctorPatientRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(doctorPatientService.createPatient(request)));
    }
}
