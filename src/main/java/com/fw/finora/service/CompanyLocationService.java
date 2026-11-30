package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.CompanyLocationFilterRequest;
import com.fw.finora.DTO.request.CompanyLocationRequest;
import com.fw.finora.DTO.response.CompanyLocationResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyLocationUpdateRequest;
import jakarta.validation.Valid;

public interface CompanyLocationService {
    CompanyLocationResponse add(@Valid CompanyLocationRequest request);

    PageResponse<CompanyLocationResponse> getAll(CompanyLocationFilterRequest filter);

    CompanyLocationResponse getById(Long id);

    CompanyLocationResponse update(@Valid CompanyLocationUpdateRequest request);

    void delete(Long id);
}
