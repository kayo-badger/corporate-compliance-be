package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.CompanyLicenceFilterRequest;
import com.fw.finora.DTO.request.CompanyLicenceRequest;
import com.fw.finora.DTO.response.CompanyLicenceResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyLicenceUpdateRequest;
import com.fw.finora.DTO.util.CompanyLicenceUtilDto;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.CompanyLicence;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.exception.ValidationException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.CompanyLicenceSpecification;
import com.fw.finora.repository.CompanyLicenceRepository;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.service.CompanyLicenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class CompanyLicenceServiceImpl implements CompanyLicenceService {

    private final CompanyLicenceRepository repository;
    private final CompanyLicenceUtilDto utilDto;
    private final CompanyRepository companyRepository;

    @Override
    public CompanyLicenceResponse add(CompanyLicenceRequest request) {
        Company company = findCompany(request.getCompanyId());
        if (repository.existsByCompanyIdAndNumberAndDeletedAtIsNull(company.getId(), request.getNumber().trim())) {
            throw ValidationException.of("number", "licence number already exists for this company");
        }
        CompanyLicence entity = utilDto.requestToEntity(request);
        entity.setCompany(company);
        entity.setName(request.getName().trim());
        entity.setNumber(request.getNumber().trim());
        repository.save(entity);
        return CompanyLicenceResponse.of(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyLicenceResponse> getAll(CompanyLicenceFilterRequest filter) {
        Pageable page = PaginateHelper.pageable(filter.getOffset(), filter.getLimit(), filter.getSortBy());
        Page<CompanyLicence> result = repository.findAll(CompanyLicenceSpecification.build(filter), page);
        return new PageResponse<>(result.map(CompanyLicenceResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyLicenceResponse getById(Long id) {
        return CompanyLicenceResponse.of(findById(id));
    }

    @Override
    public CompanyLicenceResponse update(CompanyLicenceUpdateRequest request) {
        CompanyLicence entity = findById(request.getId());
        if (request.getNumber() != null && !request.getNumber().trim().equalsIgnoreCase(entity.getNumber())) {
            if (repository.existsByCompanyIdAndNumberAndDeletedAtIsNull(entity.getCompany().getId(), request.getNumber().trim())) {
                throw ValidationException.of("number", "licence number already exists for this company");
            }
        }
        utilDto.setUpdatedValue(entity, request);
        repository.save(entity);
        return CompanyLicenceResponse.of(entity);
    }

    @Override
    public void delete(Long id) {
        CompanyLicence entity = findById(id);
        entity.setDeletedAt(LocalDateTime.now());
        repository.save(entity);
    }

    private CompanyLicence findById(Long id) {
        CompanyLicence e = repository.findById(id).orElseThrow(() -> new CustomApiException("Company licence with given id " + id + " does not exist"));
        if (e.getDeletedAt() != null) throw new CustomApiException("Company licence with given id " + id + " does not exist");
        return e;
    }

    private Company findCompany(Long id) {
        Company c = companyRepository.findById(id).orElseThrow(() -> new CustomApiException("Company with given id " + id + " does not exist"));
        if (c.getDeletedAt() != null) throw new CustomApiException("Company with given id " + id + " does not exist");
        return c;
    }
}
