package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.ServiceCategoryRequest;
import com.fw.finora.DTO.update.ServiceCategoryUpdateRequest;
import com.fw.finora.entity.ServiceCategory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ServiceCategoryUtilDto implements CommonUtilDto<ServiceCategory, ServiceCategoryRequest, ServiceCategoryUpdateRequest> {

    @Override
    public ServiceCategory requestToEntity(ServiceCategoryRequest request) {
        return ServiceCategory.builder()
                .name(request.getName())
                .description(request.getDescription())
                .build();
    }

    @Override
    public void setUpdatedValue(ServiceCategory category, ServiceCategoryUpdateRequest updateRequest) {
        if (StringUtils.hasText(updateRequest.getName())) {
            category.setName(updateRequest.getName().trim());
        }
        if (updateRequest.getDescription() != null) {
            category.setDescription(updateRequest.getDescription());
        }
    }
}
