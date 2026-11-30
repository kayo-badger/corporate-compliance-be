package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.ServiceCategoryFilterRequest;
import com.fw.finora.DTO.request.ServiceCategoryRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceCategoryResponse;
import com.fw.finora.DTO.update.ServiceCategoryUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.ServiceCategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.SERVICE_CATEGORY_APP)
public class ServiceCategoryController {

    private final ServiceCategoryService serviceCategoryService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_service_category', 'is_admin')")
    public ServerResponse<ServiceCategoryResponse> addServiceCategory(@Valid @RequestBody ServiceCategoryRequest request) {
        return ServerResponse.successfulResponse(serviceCategoryService.addServiceCategory(request), ResponseStatus.CREATED, "Service category created successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_service_category','delete_service_category','update_service_category', 'view_service_category', 'is_admin')")
    public ServerResponse<PageResponse<ServiceCategoryResponse>> getServiceCategories(@ModelAttribute ServiceCategoryFilterRequest filterRequest) {
        return ServerResponse.successfulResponse(serviceCategoryService.getAllServiceCategories(filterRequest), ResponseStatus.SUCCESS, "Service categories fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_service_category','delete_service_category','update_service_category', 'view_service_category', 'is_admin')")
    public ServerResponse<ServiceCategoryResponse> getServiceCategoryById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(serviceCategoryService.getServiceCategoryById(id), ResponseStatus.SUCCESS, "Service category fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_service_category', 'is_admin')")
    public ServerResponse<ServiceCategoryResponse> updateServiceCategory(@Valid @RequestBody ServiceCategoryUpdateRequest updateRequest) {
        return ServerResponse.successfulResponse(serviceCategoryService.updateServiceCategory(updateRequest), ResponseStatus.SUCCESS, "Service category updated successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('delete_service_category', 'is_admin')")
    public ServerResponse<Void> deleteServiceCategory(@PathVariable("id") Long id) {
        serviceCategoryService.deleteServiceCategory(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Service category deleted successfully");
    }
}
