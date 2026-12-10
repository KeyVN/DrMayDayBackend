package com.example.drmayday.features.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationSettingsResponse {

    @JsonProperty("appointment_reminder_enabled")
    private Boolean appointmentReminderEnabled;

    @JsonProperty("lab_result_enabled")
    private Boolean labResultEnabled;

    @JsonProperty("uas7_reminder_enabled")
    private Boolean uas7ReminderEnabled;

    @JsonProperty("sound_enabled")
    private Boolean soundEnabled;
}
