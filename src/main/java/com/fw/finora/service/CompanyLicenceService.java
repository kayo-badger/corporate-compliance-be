package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.CompanyLicenceFilterRequest;
import com.fw.finora.DTO.request.CompanyLicenceRequest;
import com.fw.finora.DTO.response.CompanyLicenceResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyLicenceUpdateRequest;
import jakarta.validation.Valid;

public interface CompanyLicenceService {
    CompanyLicenceResponse add(@Valid CompanyLicenceRequest request);

    PageResponse<CompanyLicenceResponse> getAll(CompanyLicenceFilterRequest filter);

    CompanyLicenceResponse getById(Long id);

    CompanyLicenceResponse update(@Valid CompanyLicenceUpdateRequest request);

    void delete(Long id);
}
