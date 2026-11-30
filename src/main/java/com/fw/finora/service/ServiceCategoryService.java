package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.ServiceCategoryFilterRequest;
import com.fw.finora.DTO.request.ServiceCategoryRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceCategoryResponse;
import com.fw.finora.DTO.update.ServiceCategoryUpdateRequest;
import jakarta.validation.Valid;

public interface ServiceCategoryService {
    ServiceCategoryResponse addServiceCategory(@Valid ServiceCategoryRequest request);

    PageResponse<ServiceCategoryResponse> getAllServiceCategories(ServiceCategoryFilterRequest filterRequest);

    ServiceCategoryResponse getServiceCategoryById(Long id);

    ServiceCategoryResponse updateServiceCategory(@Valid ServiceCategoryUpdateRequest updateRequest);

    void deleteServiceCategory(Long id);
}
