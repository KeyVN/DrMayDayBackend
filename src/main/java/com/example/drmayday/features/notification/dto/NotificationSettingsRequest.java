package com.example.drmayday.features.notification.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationSettingsRequest {

    @JsonProperty("appointment_reminder_enabled")
    @JsonAlias("appointmentReminderEnabled")
    private Boolean appointmentReminderEnabled;

    @JsonProperty("lab_result_enabled")
    @JsonAlias("labResultEnabled")
    private Boolean labResultEnabled;

    @JsonProperty("uas7_reminder_enabled")
    @JsonAlias("uas7ReminderEnabled")
    private Boolean uas7ReminderEnabled;

    @JsonProperty("sound_enabled")
    @JsonAlias("soundEnabled")
    private Boolean soundEnabled;
}
