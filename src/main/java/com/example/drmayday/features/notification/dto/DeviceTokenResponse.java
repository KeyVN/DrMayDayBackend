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
public class DeviceTokenResponse {

    @JsonProperty("fcm_token")
    private String fcmToken;

    @JsonProperty("device_type")
    private String deviceType;
}
