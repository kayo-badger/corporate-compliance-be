package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.CompanyStakeholderFilterRequest;
import com.fw.finora.DTO.request.CompanyStakeholderRequest;
import com.fw.finora.DTO.response.CompanyStakeholderResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyStakeholderUpdateRequest;
import jakarta.validation.Valid;

public interface CompanyStakeholderService {
    CompanyStakeholderResponse add(@Valid CompanyStakeholderRequest request);

    PageResponse<CompanyStakeholderResponse> getAll(CompanyStakeholderFilterRequest filter);

    CompanyStakeholderResponse getById(Long id);

    CompanyStakeholderResponse update(@Valid CompanyStakeholderUpdateRequest request);

    void delete(Long id);
}
