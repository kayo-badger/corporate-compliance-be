package com.fw.finora.service;

import com.fw.finora.DTO.request.CompanyProfileUpdateRequest;
import com.fw.finora.DTO.response.CompanyProfileResponse;

public interface CompanyProfileService {
    CompanyProfileResponse getProfile(Long companyId);

    CompanyProfileResponse updateProfile(CompanyProfileUpdateRequest request);
}
