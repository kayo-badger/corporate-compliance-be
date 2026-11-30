package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.ServiceFilterRequest;
import com.fw.finora.DTO.request.ServiceRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceResponse;
import com.fw.finora.DTO.update.ServiceUpdateRequest;
import jakarta.validation.Valid;

import java.util.List;

public interface ServiceCatalogService {
    ServiceResponse addService(@Valid ServiceRequest serviceRequest);

    PageResponse<ServiceResponse> getAllServices(ServiceFilterRequest serviceFilterRequest);

    ServiceResponse getServiceById(Long id);

    ServiceResponse updateService(@Valid ServiceUpdateRequest serviceUpdateRequest);

    ServiceResponse archiveService(Long id);

    ServiceResponse restoreService(Long id);

    void deleteService(Long id);

}
