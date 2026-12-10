package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Only the fields that are sent are updated; items, when sent, replace every existing item. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePrescriptionRequest {

    @JsonProperty("trang_thai_don")
    @JsonAlias("prescription_status")
    private String trangThaiDon;

    @JsonProperty("ghi_chu_dieu_tri")
    @JsonAlias("treatment_notes")
    private String ghiChuDieuTri;

    @JsonProperty("items")
    private List<PrescriptionItemRequest> items;
}
