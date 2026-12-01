package com.example.drmayday.features.whealcharacteristic.service;

import com.example.drmayday.features.whealcharacteristic.dto.CreateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.UpdateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.WhealCharacteristicResponse;

import java.util.List;

public interface WhealCharacteristicService {

    /** WHEAL_CREATE - Creates a named wheal characteristic. */
    WhealCharacteristicResponse createWhealCharacteristic(CreateWhealCharacteristicRequest request);

    /** WHEAL_LIST - Lists wheal characteristics for the lesion-detail dropdown. */
    List<WhealCharacteristicResponse> getWhealCharacteristics();

    /** WHEAL_UPDATE - Updates the name and description of a wheal characteristic. */
    WhealCharacteristicResponse updateWhealCharacteristic(
            Long characteristicId, UpdateWhealCharacteristicRequest request);

    /** WHEAL_DELETE - Deletes a wheal characteristic that is not referenced by a lesion. */
    void deleteWhealCharacteristic(Long characteristicId);
}
