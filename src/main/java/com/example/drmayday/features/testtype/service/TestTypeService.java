package com.example.drmayday.features.testtype.service;

import com.example.drmayday.features.testtype.dto.CreateTestTypeRequest;
import com.example.drmayday.features.testtype.dto.TestTypeResponse;
import com.example.drmayday.features.testtype.dto.UpdateTestTypeRequest;

import java.util.List;

public interface TestTypeService {

    /** TEST_TYPE_CREATE - Creates a named provocation test type. */
    TestTypeResponse createTestType(CreateTestTypeRequest request);

    /** TEST_TYPE_LIST - Lists all test types ordered by their generated IDs. */
    List<TestTypeResponse> getTestTypes();

    /** TEST_TYPE_GET - Returns one test type by its generated ID. */
    TestTypeResponse getTestType(Long testTypeId);

    /** TEST_TYPE_UPDATE - Updates the name and optional procedure details of a test type. */
    TestTypeResponse updateTestType(Long testTypeId, UpdateTestTypeRequest request);

    /** TEST_TYPE_DELETE - Deletes an unused test type. */
    void deleteTestType(Long testTypeId);
}
