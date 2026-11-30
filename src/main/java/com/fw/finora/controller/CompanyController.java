package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.CompanyFilterRequest;
import com.fw.finora.DTO.request.CompanyRequest;
import com.fw.finora.DTO.response.CompanyResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.CompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.COMPANY_APP)
public class CompanyController {

    private final CompanyService companyService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_company', 'is_admin')")
    public ServerResponse<CompanyResponse> addCompany(@Valid @RequestBody CompanyRequest companyRequest) {
        return ServerResponse.successfulResponse(companyService.addCompany(companyRequest), ResponseStatus.CREATED, "Company added successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_company', 'update_company', 'view_company', 'is_admin')")
    public ServerResponse<PageResponse<CompanyResponse>> getCompanies(@ModelAttribute CompanyFilterRequest companyFilterRequest) {
        return ServerResponse.successfulResponse(companyService.getAllCompanies(companyFilterRequest), ResponseStatus.SUCCESS, "Companies fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyResponse> updateCompany(@Valid @RequestBody CompanyUpdateRequest companyUpdateRequest) {
        return ServerResponse.successfulResponse(companyService.updateCompany(companyUpdateRequest), ResponseStatus.SUCCESS, "Company updated successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_company', 'update_company', 'view_company', 'is_admin')")
    public ServerResponse<CompanyResponse> getCompanyById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(companyService.getCompanyById(id), ResponseStatus.SUCCESS, "Company fetched successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID)
    @PreAuthorize("hasAnyAuthority('delete_company', 'is_admin')")
    public ServerResponse<Object> delete(@PathVariable("id") Long id) {
        companyService.delete(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Company licence deleted successfully");
    }
}
