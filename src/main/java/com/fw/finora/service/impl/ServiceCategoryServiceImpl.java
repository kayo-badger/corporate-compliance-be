package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.ServiceCategoryFilterRequest;
import com.fw.finora.DTO.request.ServiceCategoryRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceCategoryResponse;
import com.fw.finora.DTO.update.ServiceCategoryUpdateRequest;
import com.fw.finora.DTO.util.ServiceCategoryUtilDto;
import com.fw.finora.entity.ServiceCategory;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.exception.ValidationException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.ServiceCategorySpecification;
import com.fw.finora.repository.ServiceCategoryRepository;
import com.fw.finora.service.ServiceCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class ServiceCategoryServiceImpl implements ServiceCategoryService {

    private final ServiceCategoryRepository serviceCategoryRepository;
    private final ServiceCategoryUtilDto serviceCategoryUtilDto;

    @Override
    public ServiceCategoryResponse addServiceCategory(ServiceCategoryRequest request) {
        String name = request.getName().trim();
        if (serviceCategoryRepository.existsByNameIgnoreCaseAndDeletedAtIsNull(name)) {
            throw ValidationException.of("name", "already in use");
        }
        ServiceCategory category = serviceCategoryUtilDto.requestToEntity(request);
        category.setName(name);
        serviceCategoryRepository.save(category);
        return ServiceCategoryResponse.of(category);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ServiceCategoryResponse> getAllServiceCategories(ServiceCategoryFilterRequest filterRequest) {
        Pageable page = PaginateHelper.pageable(filterRequest.getOffset(), filterRequest.getLimit(), filterRequest.getSortBy());
        Page<ServiceCategory> categories = serviceCategoryRepository.findAll(ServiceCategorySpecification.build(filterRequest), page);
        return new PageResponse<>(categories.map(ServiceCategoryResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceCategoryResponse getServiceCategoryById(Long id) {
        return ServiceCategoryResponse.of(findById(id));
    }

    @Override
    public ServiceCategoryResponse updateServiceCategory(ServiceCategoryUpdateRequest updateRequest) {
        ServiceCategory category = findById(updateRequest.getId());
        if (updateRequest.getName() != null && serviceCategoryRepository.existsByNameIgnoreCaseAndDeletedAtIsNull(updateRequest.getName().trim())) {
            if (!category.getName().equalsIgnoreCase(updateRequest.getName().trim())) {
                throw ValidationException.of("name", "already in use");
            }
        }
        serviceCategoryUtilDto.setUpdatedValue(category, updateRequest);
        serviceCategoryRepository.save(category);
        return ServiceCategoryResponse.of(category);
    }

    @Override
    public void deleteServiceCategory(Long id) {
        ServiceCategory category = findById(id);
        category.setDeletedAt(LocalDateTime.now());
        serviceCategoryRepository.save(category);
    }

    private ServiceCategory findById(Long id) {
        ServiceCategory category = serviceCategoryRepository.findById(id).orElseThrow(() -> new CustomApiException("Service category with given id " + id + " does not exist"));
        if (category.getDeletedAt() != null) {
            throw new CustomApiException("Service category with given id " + id + " does not exist");
        }
        return category;
    }
}
