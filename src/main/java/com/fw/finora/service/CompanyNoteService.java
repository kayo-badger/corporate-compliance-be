package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.CompanyNoteFilterRequest;
import com.fw.finora.DTO.request.CompanyNoteRequest;
import com.fw.finora.DTO.response.CompanyNoteResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyNoteUpdateRequest;
import jakarta.validation.Valid;

public interface CompanyNoteService {
    CompanyNoteResponse add(@Valid CompanyNoteRequest request);

    PageResponse<CompanyNoteResponse> getAll(CompanyNoteFilterRequest filter);

    CompanyNoteResponse getById(Long id);

    CompanyNoteResponse update(@Valid CompanyNoteUpdateRequest request);

    void delete(Long id);
}
