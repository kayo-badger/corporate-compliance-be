package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.CompanyNoteFilterRequest;
import com.fw.finora.DTO.request.CompanyNoteRequest;
import com.fw.finora.DTO.response.CompanyNoteResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyNoteUpdateRequest;
import com.fw.finora.DTO.util.CompanyNoteUtilDto;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.CompanyNote;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.CompanyNoteSpecification;
import com.fw.finora.repository.AppUserRepository;
import com.fw.finora.repository.CompanyNoteRepository;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.security.SecurityUtils;
import com.fw.finora.service.CompanyNoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class CompanyNoteServiceImpl implements CompanyNoteService {

    private final CompanyNoteRepository repository;
    private final CompanyNoteUtilDto utilDto;
    private final CompanyRepository companyRepository;
    private final AppUserRepository appUserRepository;

    @Override
    public CompanyNoteResponse add(CompanyNoteRequest request) {
        Company company = findCompany(request.getCompanyId());
        CompanyNote entity = utilDto.requestToEntity(request);
        entity.setCompany(company);
        entity.setAuthor(resolveAuthor());
        repository.save(entity);
        return CompanyNoteResponse.of(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyNoteResponse> getAll(CompanyNoteFilterRequest filter) {
        Pageable page = PaginateHelper.pageable(filter.getOffset(), filter.getLimit(), filter.getSortBy());
        Page<CompanyNote> result = repository.findAll(CompanyNoteSpecification.build(filter), page);
        return new PageResponse<>(result.map(CompanyNoteResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyNoteResponse getById(Long id) {
        return CompanyNoteResponse.of(findById(id));
    }

    @Override
    public CompanyNoteResponse update(CompanyNoteUpdateRequest request) {
        CompanyNote entity = findById(request.getId());
        utilDto.setUpdatedValue(entity, request);
        repository.save(entity);
        return CompanyNoteResponse.of(entity);
    }

    @Override
    public void delete(Long id) {
        CompanyNote entity = findById(id);
        entity.setDeletedAt(LocalDateTime.now());
        repository.save(entity);
    }

    private CompanyNote findById(Long id) {
        CompanyNote e = repository.findById(id).orElseThrow(() -> new CustomApiException("Company note with given id " + id + " does not exist"));
        if (e.getDeletedAt() != null) throw new CustomApiException("Company note with given id " + id + " does not exist");
        return e;
    }

    private Company findCompany(Long id) {
        Company c = companyRepository.findById(id).orElseThrow(() -> new CustomApiException("Company with given id " + id + " does not exist"));
        if (c.getDeletedAt() != null) throw new CustomApiException("Company with given id " + id + " does not exist");
        return c;
    }

    private AppUser resolveAuthor() {
        try {
            String email = SecurityUtils.getCurrentUserEmail();
            if (email != null) {
                return appUserRepository.findByEmail(email).orElse(null);
            }
        } catch (Exception ignored) {}
        return null;
    }
}
