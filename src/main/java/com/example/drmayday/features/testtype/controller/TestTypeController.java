package com.example.drmayday.features.testtype.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.testtype.dto.CreateTestTypeRequest;
import com.example.drmayday.features.testtype.dto.TestTypeResponse;
import com.example.drmayday.features.testtype.dto.UpdateTestTypeRequest;
import com.example.drmayday.features.testtype.service.TestTypeService;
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
@RequestMapping("/api/v1/test-types")
@RequiredArgsConstructor
public class TestTypeController {

    private final TestTypeService testTypeService;

    /** TEST_TYPE_CREATE - Creates a test type; restricted to administrators. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<TestTypeResponse>> createTestType(
            @Valid @RequestBody(required = false) CreateTestTypeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully", testTypeService.createTestType(request)));
    }

    /** TEST_TYPE_LIST - Lists test types in generated-ID order for authenticated users. */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<TestTypeResponse>>> getTestTypes() {
        return ResponseEntity.ok(BaseResponse.ok(testTypeService.getTestTypes()));
    }

    /** TEST_TYPE_GET - Returns one test type for authenticated users. */
    @GetMapping("/{test_type_id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<TestTypeResponse>> getTestType(
            @PathVariable("test_type_id") Long testTypeId) {
        return ResponseEntity.ok(BaseResponse.ok(testTypeService.getTestType(testTypeId)));
    }

    /** TEST_TYPE_UPDATE - Updates a test type; restricted to administrators. */
    @PutMapping("/{test_type_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<TestTypeResponse>> updateTestType(
            @PathVariable("test_type_id") Long testTypeId,
            @Valid @RequestBody(required = false) UpdateTestTypeRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Updated successfully",
                testTypeService.updateTestType(testTypeId, request)));
    }

    /** TEST_TYPE_DELETE - Deletes an unused test type; restricted to administrators. */
    @DeleteMapping("/{test_type_id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteTestType(
            @PathVariable("test_type_id") Long testTypeId) {
        testTypeService.deleteTestType(testTypeId);
        return ResponseEntity.ok(BaseResponse.success("Deleted successfully", null));
    }
}
