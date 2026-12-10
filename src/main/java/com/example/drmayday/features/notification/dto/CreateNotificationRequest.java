package com.example.drmayday.features.notification.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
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
public class CreateNotificationRequest {

    @JsonProperty("account_id")
    @JsonAlias("accountId")
    private Long accountId;

    @JsonProperty("user_id")
    @JsonAlias("userId")
    private Long userId;

    @JsonProperty("person_id")
    @JsonAlias("personId")
    private Long personId;

    @NotBlank(message = "2001")
    @JsonProperty("title")
    private String title;

    @NotBlank(message = "2001")
    @JsonProperty("body")
    private String body;

    @NotBlank(message = "2001")
    @Pattern(regexp = "^(\\s*|\\s*(appointment|lab_result|general)\\s*)$", message = "2003")
    @JsonProperty("type")
    private String type;

    @JsonProperty("reference_id")
    @JsonAlias("referenceId")
    private String referenceId;
}
