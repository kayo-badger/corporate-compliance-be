package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.CompanyNoteFilterRequest;
import com.fw.finora.DTO.request.CompanyNoteRequest;
import com.fw.finora.DTO.response.CompanyNoteResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyNoteUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.CompanyNoteService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.COMPANY_NOTE_APP)
public class CompanyNoteController {

    private final CompanyNoteService service;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyNoteResponse> add(@Valid @RequestBody CompanyNoteRequest request) {
        return ServerResponse.successfulResponse(service.add(request), ResponseStatus.CREATED, "Company note added successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'view_company', 'is_admin')")
    public ServerResponse<PageResponse<CompanyNoteResponse>> get(@ModelAttribute CompanyNoteFilterRequest filter) {
        return ServerResponse.successfulResponse(service.getAll(filter), ResponseStatus.SUCCESS, "Company notes fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company','delete_company', 'view_company', 'is_admin')")
    public ServerResponse<CompanyNoteResponse> getById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(service.getById(id), ResponseStatus.SUCCESS, "Company note fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_company', 'is_admin')")
    public ServerResponse<CompanyNoteResponse> update(@Valid @RequestBody CompanyNoteUpdateRequest request) {
        return ServerResponse.successfulResponse(service.update(request), ResponseStatus.SUCCESS, "Company note updated successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID)
    @PreAuthorize("hasAnyAuthority('delete_company', 'is_admin')")
    public ServerResponse<Object> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Company note deleted successfully");
    }
}
