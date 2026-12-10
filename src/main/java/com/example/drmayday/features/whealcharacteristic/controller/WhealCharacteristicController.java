package com.example.drmayday.features.whealcharacteristic.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.whealcharacteristic.dto.CreateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.UpdateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.WhealCharacteristicResponse;
import com.example.drmayday.features.whealcharacteristic.service.WhealCharacteristicService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/wheal-characteristics")
@RequiredArgsConstructor
public class WhealCharacteristicController {

    private final WhealCharacteristicService whealCharacteristicService;

    /** WHEAL_CREATE - Creates a wheal characteristic; restricted to administrators. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<WhealCharacteristicResponse>> createWhealCharacteristic(
            @Valid @RequestBody(required = false) CreateWhealCharacteristicRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully",
                        whealCharacteristicService.createWhealCharacteristic(request)));
    }

    /** WHEAL_LIST - Lists wheal characteristics for authenticated users. */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<WhealCharacteristicResponse>>> getWhealCharacteristics() {
        return ResponseEntity.ok(BaseResponse.ok(whealCharacteristicService.getWhealCharacteristics()));
    }

    /** WHEAL_UPDATE - Updates a wheal characteristic; restricted to administrators. */
    @PutMapping("/{characteristic_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<WhealCharacteristicResponse>> updateWhealCharacteristic(
            @PathVariable("characteristic_id") Long characteristicId,
            @Valid @RequestBody(required = false) UpdateWhealCharacteristicRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Updated successfully",
                whealCharacteristicService.updateWhealCharacteristic(characteristicId, request)));
    }

    /** WHEAL_DELETE - Deletes an unreferenced wheal characteristic; restricted to administrators. */
    @DeleteMapping("/{characteristic_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteWhealCharacteristic(
            @PathVariable("characteristic_id") Long characteristicId) {
        whealCharacteristicService.deleteWhealCharacteristic(characteristicId);
        return ResponseEntity.ok(BaseResponse.success("Deleted successfully", null));
    }
}
