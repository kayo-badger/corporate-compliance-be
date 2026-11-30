package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.CompanyServiceFilterRequest;
import com.fw.finora.DTO.request.CompanyServiceRequest;
import com.fw.finora.DTO.response.CompanyServiceResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyServiceUpdateRequest;
import jakarta.validation.Valid;

public interface EngagementService {
    CompanyServiceResponse addCompanyService(@Valid CompanyServiceRequest engagementRequest);

    PageResponse<CompanyServiceResponse> getAllCompanyServices(CompanyServiceFilterRequest engagementFilterRequest);

    CompanyServiceResponse getCompanyServiceById(Long id);

    CompanyServiceResponse updateCompanyService(@Valid CompanyServiceUpdateRequest engagementUpdateRequest);

    void deleteEngagement(Long id);
}
