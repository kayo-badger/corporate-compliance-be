package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.CompanyLocationFilterRequest;
import com.fw.finora.DTO.request.CompanyLocationRequest;
import com.fw.finora.DTO.response.CompanyLocationResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyLocationUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.CompanyLocationService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.COMPANY_LOCATION_APP)
public class CompanyLocationController {

    private final CompanyLocationService service;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyLocationResponse> add(@Valid @RequestBody CompanyLocationRequest request) {
        return ServerResponse.successfulResponse(service.add(request), ResponseStatus.CREATED, "Company location added successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'view_company', 'is_admin')")
    public ServerResponse<PageResponse<CompanyLocationResponse>> get(@ModelAttribute CompanyLocationFilterRequest filter) {
        return ServerResponse.successfulResponse(service.getAll(filter), ResponseStatus.SUCCESS, "Company locations fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'view_company', 'is_admin')")
    public ServerResponse<CompanyLocationResponse> getById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(service.getById(id), ResponseStatus.SUCCESS, "Company location fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyLocationResponse> update(@Valid @RequestBody CompanyLocationUpdateRequest request) {
        return ServerResponse.successfulResponse(service.update(request), ResponseStatus.SUCCESS, "Company location updated successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID)
    @PreAuthorize("hasAnyAuthority('delete_company', 'is_admin')")
    public ServerResponse<Object> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Company location deleted successfully");
    }
}
