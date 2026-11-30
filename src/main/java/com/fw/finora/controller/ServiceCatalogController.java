package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.ServiceFilterRequest;
import com.fw.finora.DTO.request.ServiceRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceResponse;
import com.fw.finora.DTO.update.ServiceUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.ServiceCatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.SERVICE_APP)
public class ServiceCatalogController {

    private final ServiceCatalogService serviceCatalogService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_service', 'is_admin')")
    public ServerResponse<ServiceResponse> addService(@Valid @RequestBody ServiceRequest serviceRequest) {
        return ServerResponse.successfulResponse(serviceCatalogService.addService(serviceRequest), ResponseStatus.CREATED, "Service created successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_service','delete_service','update_service', 'view_service', 'is_admin')")
    public ServerResponse<PageResponse<ServiceResponse>> getServices(@ModelAttribute ServiceFilterRequest serviceFilterRequest) {
        return ServerResponse.successfulResponse(serviceCatalogService.getAllServices(serviceFilterRequest), ResponseStatus.SUCCESS, "Services fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_service','delete_service','update_service', 'view_service', 'is_admin')")
    public ServerResponse<ServiceResponse> getServiceById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(serviceCatalogService.getServiceById(id), ResponseStatus.SUCCESS, "Service fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_service', 'is_admin')")
    public ServerResponse<ServiceResponse> updateService(@Valid @RequestBody ServiceUpdateRequest serviceUpdateRequest) {
        return ServerResponse.successfulResponse(serviceCatalogService.updateService(serviceUpdateRequest), ResponseStatus.SUCCESS, "Service updated successfully");
    }

    @PostMapping(value = PathConstant.ID + PathConstant.ARCHIVE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_service', 'is_admin')")
    public ServerResponse<ServiceResponse> archiveService(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(serviceCatalogService.archiveService(id), ResponseStatus.SUCCESS, "Service archived successfully");
    }

    @PostMapping(value = PathConstant.ID + PathConstant.RESTORE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_service', 'is_admin')")
    public ServerResponse<ServiceResponse> restoreService(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(serviceCatalogService.restoreService(id), ResponseStatus.SUCCESS, "Service restored successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('delete_service', 'is_admin')")
    public ServerResponse<Void> deleteService(@PathVariable("id") Long id) {
        serviceCatalogService.deleteService(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Service deleted successfully");
    }

}
