package com.example.drmayday.features.doctor.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.doctor.dto.DoctorScheduleResponse;
import com.example.drmayday.features.doctor.service.DoctorScheduleService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctor/schedule")
@PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
public class DoctorScheduleController {

    private final DoctorScheduleService doctorScheduleService;

    public DoctorScheduleController(DoctorScheduleService doctorScheduleService) {
        this.doctorScheduleService = doctorScheduleService;
    }

    /** DOCSCHED01 - Returns the doctor's active visit schedule in a single batched query with filter and date support. */
    @GetMapping
    public ResponseEntity<BaseResponse<DoctorScheduleResponse>> getSchedule(
            @RequestParam(name = "filter", defaultValue = "all") String filter,
            @RequestParam(name = "date", required = false) String dateStr) {
        return ResponseEntity.ok(BaseResponse.ok(doctorScheduleService.getSchedule(filter, dateStr)));
    }
}
