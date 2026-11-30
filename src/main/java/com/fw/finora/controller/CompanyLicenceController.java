package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.CompanyLicenceFilterRequest;
import com.fw.finora.DTO.request.CompanyLicenceRequest;
import com.fw.finora.DTO.response.CompanyLicenceResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyLicenceUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.CompanyLicenceService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.COMPANY_LICENCE_APP)
public class CompanyLicenceController {

    private final CompanyLicenceService service;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyLicenceResponse> add(@Valid @RequestBody CompanyLicenceRequest request) {
        return ServerResponse.successfulResponse(service.add(request), ResponseStatus.CREATED, "Company licence added successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'is_admin')")
    public ServerResponse<PageResponse<CompanyLicenceResponse>> get(@ModelAttribute CompanyLicenceFilterRequest filter) {
        return ServerResponse.successfulResponse(service.getAll(filter), ResponseStatus.SUCCESS, "Company licences fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'is_admin')")
    public ServerResponse<CompanyLicenceResponse> getById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(service.getById(id), ResponseStatus.SUCCESS, "Company licence fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','is_admin')")
    public ServerResponse<CompanyLicenceResponse> update(@Valid @RequestBody CompanyLicenceUpdateRequest request) {
        return ServerResponse.successfulResponse(service.update(request), ResponseStatus.SUCCESS, "Company licence updated successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID)
    @PreAuthorize("hasAnyAuthority('delete_company', 'is_admin')")
    public ServerResponse<Object> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Company licence deleted successfully");
    }
}
