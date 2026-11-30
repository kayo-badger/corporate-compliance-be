package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.CompanyFilterRequest;
import com.fw.finora.DTO.request.CompanyRequest;
import com.fw.finora.DTO.response.CompanyResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyUpdateRequest;
import jakarta.validation.Valid;

public interface CompanyService {
    CompanyResponse addCompany(@Valid CompanyRequest companyRequest);

    PageResponse<CompanyResponse> getAllCompanies(CompanyFilterRequest companyFilterRequest);

    CompanyResponse updateCompany(@Valid CompanyUpdateRequest companyUpdateRequest);

    CompanyResponse getCompanyById(Long id);

    void delete(Long id);
}
