package com.example.drmayday.features.medicine.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicine.dto.CreateMedicineRequest;
import com.example.drmayday.features.medicine.dto.MedicineResponse;
import com.example.drmayday.features.medicine.dto.UpdateMedicineRequest;
import com.example.drmayday.features.medicine.service.MedicineService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/medicines")
@RequiredArgsConstructor
public class MedicineController {

    private final MedicineService medicineService;

    /** MEDICINE_CREATE - Creates a catalog medicine; restricted to administrators. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<MedicineResponse>> createMedicine(
            @Valid @RequestBody(required = false) CreateMedicineRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully", medicineService.createMedicine(request)));
    }

    /** MEDICINE_LIST - Lists medicines for authenticated users. */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<MedicineResponse>>> getMedicines(
            @RequestParam(name = "treatment_group", required = false) String treatmentGroup) {
        return ResponseEntity.ok(BaseResponse.ok(medicineService.getMedicines(treatmentGroup)));
    }

    /** MEDICINE_GET - Returns one medicine for authenticated users. */
    @GetMapping("/{medicine_id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<MedicineResponse>> getMedicine(
            @PathVariable("medicine_id") String medicineId) {
        return ResponseEntity.ok(BaseResponse.ok(medicineService.getMedicine(medicineId)));
    }

    /** MEDICINE_UPDATE - Updates a medicine; restricted to administrators. */
    @PutMapping("/{medicine_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<MedicineResponse>> updateMedicine(
            @PathVariable("medicine_id") String medicineId,
            @Valid @RequestBody(required = false) UpdateMedicineRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Updated successfully",
                medicineService.updateMedicine(medicineId, request)));
    }

    /** MEDICINE_DELETE - Deletes an unreferenced medicine; restricted to administrators. */
    @DeleteMapping("/{medicine_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteMedicine(
            @PathVariable("medicine_id") String medicineId) {
        medicineService.deleteMedicine(medicineId);
        return ResponseEntity.ok(BaseResponse.success("Deleted successfully", null));
    }
}
