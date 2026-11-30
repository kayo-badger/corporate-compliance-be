package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.CompanyLocationFilterRequest;
import com.fw.finora.DTO.request.CompanyLocationRequest;
import com.fw.finora.DTO.response.CompanyLocationResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyLocationUpdateRequest;
import com.fw.finora.DTO.util.CompanyLocationUtilDto;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.CompanyLocation;
import com.fw.finora.entity.District;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.CompanyLocationSpecification;
import com.fw.finora.repository.CompanyLocationRepository;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.repository.DistrictRepository;
import com.fw.finora.service.CompanyLocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CompanyLocationServiceImpl implements CompanyLocationService {

    private final CompanyLocationRepository repository;
    private final CompanyLocationUtilDto utilDto;
    private final CompanyRepository companyRepository;
    private final DistrictRepository districtRepository;

    @Override
    public CompanyLocationResponse add(CompanyLocationRequest request) {
        Company company = findCompany(request.getCompanyId());
        CompanyLocation entity = utilDto.requestToEntity(request);
        entity.setCompany(company);
        if (request.getDistrictId() != null) {
            entity.setDistrict(findDistrict(request.getDistrictId()));
        }
        // handle isPrimary toggle
        if (Boolean.TRUE.equals(entity.getIsPrimary())) {
            unsetExistingPrimary(company.getId());
        }
        repository.save(entity);
        return CompanyLocationResponse.of(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyLocationResponse> getAll(CompanyLocationFilterRequest filter) {
        Pageable page = PaginateHelper.pageable(filter.getOffset(), filter.getLimit(), filter.getSortBy());
        Page<CompanyLocation> result = repository.findAll(CompanyLocationSpecification.build(filter), page);
        return new PageResponse<>(result.map(CompanyLocationResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyLocationResponse getById(Long id) {
        return CompanyLocationResponse.of(findById(id));
    }

    @Override
    public CompanyLocationResponse update(CompanyLocationUpdateRequest request) {
        CompanyLocation entity = findById(request.getId());
        boolean turningPrimary = Boolean.TRUE.equals(request.getIsPrimary()) && !Boolean.TRUE.equals(entity.getIsPrimary());
        if (turningPrimary) {
            unsetExistingPrimary(entity.getCompany().getId());
        }
        utilDto.setUpdatedValue(entity, request);
        if (request.getDistrictId() != null) {
            entity.setDistrict(findDistrict(request.getDistrictId()));
        }
        if (request.getMunicipalityWard() != null) entity.setMunicipalityWard(request.getMunicipalityWard());
        if (request.getSector() != null) entity.setSector(request.getSector());
        if (request.getProvince() != null) entity.setProvince(request.getProvince());
        repository.save(entity);
        return CompanyLocationResponse.of(entity);
    }

    @Override
    public void delete(Long id) {
        CompanyLocation entity = findById(id);
        entity.setDeletedAt(LocalDateTime.now());
        repository.save(entity);
    }

    private void unsetExistingPrimary(Long companyId) {
        List<CompanyLocation> existing = repository.findByCompanyIdAndDeletedAtIsNull(companyId);
        for (CompanyLocation loc : existing) {
            if (Boolean.TRUE.equals(loc.getIsPrimary())) {
                loc.setIsPrimary(false);
                repository.save(loc);
            }
        }
    }

    private CompanyLocation findById(Long id) {
        CompanyLocation e = repository.findById(id).orElseThrow(() -> new CustomApiException("Company location with given id " + id + " does not exist"));
        if (e.getDeletedAt() != null) throw new CustomApiException("Company location with given id " + id + " does not exist");
        return e;
    }

    private Company findCompany(Long id) {
        Company c = companyRepository.findById(id).orElseThrow(() -> new CustomApiException("Company with given id " + id + " does not exist"));
        if (c.getDeletedAt() != null) throw new CustomApiException("Company with given id " + id + " does not exist");
        return c;
    }

    private District findDistrict(Long id) {
        return districtRepository.findById(id).orElseThrow(() -> new CustomApiException("District with given id " + id + " does not exist"));
    }
}
