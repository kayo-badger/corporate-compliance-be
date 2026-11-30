package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.CompanyStakeholderFilterRequest;
import com.fw.finora.DTO.request.CompanyStakeholderRequest;
import com.fw.finora.DTO.response.CompanyStakeholderResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyStakeholderUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.CompanyStakeholderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.COMPANY_STAKEHOLDER_APP)
public class CompanyStakeholderController {

    private final CompanyStakeholderService service;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyStakeholderResponse> add(@Valid @RequestBody CompanyStakeholderRequest request) {
        return ServerResponse.successfulResponse(service.add(request), ResponseStatus.CREATED, "Stakeholder added successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'is_admin')")
    public ServerResponse<PageResponse<CompanyStakeholderResponse>> get(@ModelAttribute CompanyStakeholderFilterRequest filter) {
        return ServerResponse.successfulResponse(service.getAll(filter), ResponseStatus.SUCCESS, "Stakeholders fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'is_admin')")
    public ServerResponse<CompanyStakeholderResponse> getById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(service.getById(id), ResponseStatus.SUCCESS, "Stakeholder fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
   public ServerResponse<CompanyStakeholderResponse> update(@Valid @RequestBody CompanyStakeholderUpdateRequest request) {
        return ServerResponse.successfulResponse(service.update(request), ResponseStatus.SUCCESS, "Stakeholder updated successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID)
    @PreAuthorize("hasAnyAuthority('delete_company', 'is_admin')")
    public ServerResponse<Object> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Stakeholder deleted successfully");
    }
}
