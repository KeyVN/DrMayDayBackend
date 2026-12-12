package com.example.drmayday.features.doctor.service;

import com.example.drmayday.features.doctor.dto.DoctorScheduleResponse;

public interface DoctorScheduleService {

    DoctorScheduleResponse getSchedule(String filter, String dateStr);
}
