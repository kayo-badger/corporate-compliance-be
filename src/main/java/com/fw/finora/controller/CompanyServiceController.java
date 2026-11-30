package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.CompanyServiceFilterRequest;
import com.fw.finora.DTO.request.CompanyServiceRequest;
import com.fw.finora.DTO.response.CompanyServiceResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyServiceUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.EngagementService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.COMPANY_SERVICE_APP)
public class CompanyServiceController {

    private final EngagementService engagementService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_company_service', 'is_admin')")
    public ServerResponse<CompanyServiceResponse> addCompany(@Valid @RequestBody CompanyServiceRequest engagementRequest) {
        return ServerResponse.successfulResponse(engagementService.addCompanyService(engagementRequest), ResponseStatus.CREATED, "Service attached to company successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_company_service','delete_company', 'view_company_service','update_company_service', 'is_admin')")
    public ServerResponse<PageResponse<CompanyServiceResponse>> getCompanyServices(@ModelAttribute CompanyServiceFilterRequest engagementFilterRequest) {
        return ServerResponse.successfulResponse(engagementService.getAllCompanyServices(engagementFilterRequest), ResponseStatus.SUCCESS, "Company services fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_company_service','delete_company', 'view_company_service','update_company_service', 'is_admin')")
    public ServerResponse<CompanyServiceResponse> getCompanyServiceById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(engagementService.getCompanyServiceById(id), ResponseStatus.SUCCESS, "Company service fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company_service', 'is_admin')")
    public ServerResponse<CompanyServiceResponse> updateCompanyService(@Valid @RequestBody CompanyServiceUpdateRequest engagementUpdateRequest) {
        return ServerResponse.successfulResponse(engagementService.updateCompanyService(engagementUpdateRequest), ResponseStatus.SUCCESS, "Company service updated successfully");
    }


    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('delete_company', 'is_admin')")
    public ServerResponse<Void> deleteCompanyService(@PathVariable("id") Long id) {
        engagementService.deleteEngagement(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Company service deleted successfully");
    }
}
