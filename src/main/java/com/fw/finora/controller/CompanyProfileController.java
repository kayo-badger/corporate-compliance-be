package com.fw.finora.controller;

import com.fw.finora.DTO.request.CompanyProfileUpdateRequest;
import com.fw.finora.DTO.response.CompanyProfileResponse;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.CompanyProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.COMPANY_PROFILE_APP)
public class CompanyProfileController {

    private final CompanyProfileService companyProfileService;

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'view_company', 'is_admin')")
    public ServerResponse<CompanyProfileResponse> getProfile(@PathVariable("id") Long companyId) {
        return ServerResponse.successfulResponse(companyProfileService.getProfile(companyId), ResponseStatus.SUCCESS, "Company profile fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyProfileResponse> updateProfile(@Valid @RequestBody CompanyProfileUpdateRequest request) {
        return ServerResponse.successfulResponse(companyProfileService.updateProfile(request), ResponseStatus.SUCCESS, "Company profile updated successfully");
    }
}
