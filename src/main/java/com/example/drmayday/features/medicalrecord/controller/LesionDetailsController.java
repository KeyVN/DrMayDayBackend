package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.AddLesionDetailsBulkRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailResponse;
import com.example.drmayday.features.medicalrecord.dto.UpdateLesionDetailRequest;
import com.example.drmayday.features.medicalrecord.service.LesionDetailsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/lesion-details")
public class LesionDetailsController {

    private final LesionDetailsService lesionDetailsService;

    public LesionDetailsController(LesionDetailsService lesionDetailsService) {
        this.lesionDetailsService = lesionDetailsService;
    }

    /**
     * MEDICAL_RECORDS_ADD_LESION_DETAILS_BULK - Adds one or more lesion-detail entries to an exam and routes each entry to the CAP or MAN storage table based on the exam's record type.
     *
     * @param req Exam identifier and lesion-detail items to add
     * @return The newly created lesion-detail entries
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<List<LesionDetailResponse>>> addLesionDetailsBulk(
            @Valid @RequestBody AddLesionDetailsBulkRequest req) {
        List<LesionDetailResponse> data = lesionDetailsService.addLesionDetailsBulk(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Thêm chi tiết tổn thương thành công", data));
    }

    /**
     * MEDICAL_RECORDS_GET_LIST_LESION_DETAILS - Returns lesion details for an exam from the CAP or MAN storage table selected by the exam's record type.
     *
     * @param exam_id Optional exam identifier used to filter the entries
     * @return The matching lesion-detail entries
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<List<LesionDetailResponse>>> getListLesionDetails(
            @RequestParam(required = false) String exam_id) {
        List<LesionDetailResponse> data = lesionDetailsService.getListLesionDetails(exam_id);
        return ResponseEntity.ok(BaseResponse.success("Thành công", data));
    }

    /**
     * MEDICAL_RECORDS_UPDATE_LESION_DETAIL - Updates one lesion-detail entry by identifier in the CAP or MAN storage table selected by the supplied record type.
     *
     * @param id Lesion-detail identifier
     * @param loai_benh_an CAP or MAN record type; optional for this legacy route
     * @param req Lesion-detail fields to update
     * @return The updated lesion-detail entry
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<LesionDetailResponse>> updateLesionDetail(
            @PathVariable String id,
            @RequestParam(required = false) String loai_benh_an,
            @Valid @RequestBody UpdateLesionDetailRequest req) {
        LesionDetailResponse data = lesionDetailsService.updateLesionDetail(id, loai_benh_an, req);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật chi tiết tổn thương thành công", data));
    }

    /**
     * MEDICAL_RECORDS_UPDATE_LESION_DETAIL - Updates one lesion-detail entry by identifier in the CAP or MAN storage table selected by the supplied record type.
     *
     * @param recordType CAP or MAN record type
     * @param lesionDetailId Lesion-detail identifier
     * @param request Lesion-detail fields to update
     * @return The updated lesion-detail entry
     */
    @PutMapping("/{record_type}/{lesion_detail_id}")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<LesionDetailResponse>> updateLesionDetailByType(
            @PathVariable("record_type") String recordType,
            @PathVariable("lesion_detail_id") String lesionDetailId,
            @Valid @RequestBody UpdateLesionDetailRequest request) {
        LesionDetailResponse data = lesionDetailsService.updateLesionDetail(lesionDetailId, recordType, request);
        return ResponseEntity.ok(BaseResponse.success("Chi tiết tổn thương đã được cập nhật", data));
    }

    /**
     * MEDICAL_RECORDS_DELETE_LESION_DETAIL - Deletes one lesion-detail entry by identifier from the CAP or MAN storage table selected by the supplied record type.
     *
     * @param id Lesion-detail identifier
     * @param loai_benh_an CAP or MAN record type; optional for this legacy route
     * @return A success response with no data
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteLesionDetail(
            @PathVariable String id,
            @RequestParam(required = false) String loai_benh_an) {
        lesionDetailsService.deleteLesionDetail(id, loai_benh_an);
        return ResponseEntity.ok(BaseResponse.success("Xóa chi tiết tổn thương thành công", null));
    }

    /**
     * MEDICAL_RECORDS_DELETE_LESION_DETAIL - Deletes one lesion-detail entry by identifier from the CAP or MAN storage table selected by the supplied record type.
     *
     * @param recordType CAP or MAN record type
     * @param lesionDetailId Lesion-detail identifier
     * @return A success response with no data
     */
    @DeleteMapping("/{record_type}/{lesion_detail_id}")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteLesionDetailByType(
            @PathVariable("record_type") String recordType,
            @PathVariable("lesion_detail_id") String lesionDetailId) {
        lesionDetailsService.deleteLesionDetail(lesionDetailId, recordType);
        return ResponseEntity.ok(BaseResponse.success("Xóa chi tiết tổn thương thành công", null));
    }
}
