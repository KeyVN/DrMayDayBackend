package com.example.drmayday.features.medicine.service;

import com.example.drmayday.features.medicine.dto.CreateMedicineRequest;
import com.example.drmayday.features.medicine.dto.MedicineResponse;
import com.example.drmayday.features.medicine.dto.UpdateMedicineRequest;

import java.util.List;

public interface MedicineService {

    /** MEDICINE_CREATE - Adds a medicine to the catalog. */
    MedicineResponse createMedicine(CreateMedicineRequest request);

    /** MEDICINE_LIST - Lists medicines, optionally filtered by treatment group. */
    List<MedicineResponse> getMedicines(String treatmentGroup);

    /** MEDICINE_GET - Returns one medicine by its catalog ID. */
    MedicineResponse getMedicine(String medicineId);

    /** MEDICINE_UPDATE - Updates the name and optional medicine details. */
    MedicineResponse updateMedicine(String medicineId, UpdateMedicineRequest request);

    /** MEDICINE_DELETE - Deletes a medicine that is not referenced by a prescription. */
    void deleteMedicine(String medicineId);
}
