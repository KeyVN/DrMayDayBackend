package com.example.drmayday.features.prescription.service;

import com.example.drmayday.features.prescription.dto.CreatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionResponse;
import com.example.drmayday.features.prescription.dto.StopMedicationResponse;
import com.example.drmayday.features.prescription.dto.UpdatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.UpsertStopMedicationRequest;

import java.time.LocalDate;
import java.util.List;

public interface PrescriptionService {

    /** PRESCRIPTIONS_CREATE_PRESCRIPTIONS - Creates a record-level prescription and its required item list. */
    PrescriptionResponse createPrescription(CreatePrescriptionRequest req);

    /** PRESCRIPTIONS_GET_PRESCRIPTIONS - Returns prescriptions matching the supported record/date/status filters. */
    List<PrescriptionResponse> getPrescriptions(Long recordId, String status, LocalDate prescribedFrom,
                                                LocalDate prescribedTo, Integer page, Integer pageSize);

    /** PRESCRIPTIONS_UPDATE_PRESCRIPTION - Applies a partial update and optionally replaces prescription items. */
    PrescriptionResponse updatePrescription(Long prescriptionId, UpdatePrescriptionRequest req);

    /** PRESCRIPTIONS_UPSERT_STOP_MEDICATION - Replaces all stop-medication instructions for a prescription. */
    StopMedicationResponse upsertStopMedication(UpsertStopMedicationRequest req);

    /** PRESCRIPTIONS_GET_STOP_MEDICATION - Returns stop-medication instructions for a prescription. */
    StopMedicationResponse getStopMedication(Long prescriptionId);
}
