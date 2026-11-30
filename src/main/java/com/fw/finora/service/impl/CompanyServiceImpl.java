package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.CompanyFilterRequest;
import com.fw.finora.DTO.request.CompanyRequest;
import com.fw.finora.DTO.response.CompanyResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyUpdateRequest;
import com.fw.finora.DTO.util.CompanyUtilDto;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.Company;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.CompanySpecification;
import com.fw.finora.repository.ClientRepository;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.service.CompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class CompanyServiceImpl implements CompanyService {

    private final CompanyUtilDto companyUtilDto;
    private final CompanyRepository companyRepository;
    private final ClientRepository clientRepository;

    @Override
    public CompanyResponse addCompany(CompanyRequest companyRequest) {
        Company company = companyUtilDto.requestToEntity(companyRequest);
        company.setOwner(findOwner(companyRequest.getOwnerId()));
        companyRepository.save(company);
        return CompanyResponse.of(company);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyResponse> getAllCompanies(CompanyFilterRequest companyFilterRequest) {
        Pageable page = PaginateHelper.pageable(companyFilterRequest.getOffset(), companyFilterRequest.getLimit(), companyFilterRequest.getSortBy());
        Page<Company> companies = companyRepository.findAll(CompanySpecification.build(companyFilterRequest), page);
        return new PageResponse<>(companies.map(CompanyResponse::of));
    }

    @Override
    public CompanyResponse updateCompany(CompanyUpdateRequest companyUpdateRequest) {
        Company company = findCompanyById(companyUpdateRequest.getId());
        if (companyUpdateRequest.getOwnerId() != null) {
            company.setOwner(findOwner(companyUpdateRequest.getOwnerId()));
        }
        companyUtilDto.setUpdatedValue(company, companyUpdateRequest);
        companyRepository.save(company);
        return CompanyResponse.of(company);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyResponse getCompanyById(Long id) {
        return CompanyResponse.of(findCompanyById(id));
    }

    @Override
    public void delete(Long id) {
        Company company = findCompanyById(id);
        company.setDeletedAt(LocalDateTime.now());
        companyRepository.save(company);
    }


    private Company findCompanyById(Long id) {
        Company c = companyRepository.findById(id).orElseThrow(() -> new CustomApiException("Company with given id " + id + " does not exist"));
        if (c.getDeletedAt() != null)
            throw new CustomApiException("Company licence with given id " + id + " does not exist");
        return c;
    }

    private Client findOwner(Long ownerId) {
        if (ownerId == null) {
            return null;
        }
        return clientRepository.findById(ownerId).orElseThrow(() -> new CustomApiException("Owner with given id " + ownerId + " does not exist"));
    }
}
