package com.example.drmayday.features.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceTokenRequest {

    @NotBlank(message = "2001")
    @JsonProperty("fcm_token")
    private String fcmToken;

    @NotBlank(message = "2001")
    @Pattern(regexp = "^(\\s*|\\s*(android|ios)\\s*)$", message = "2003")
    @JsonProperty("device_type")
    private String deviceType;
}
