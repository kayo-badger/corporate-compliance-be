package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.CompanyStakeholderFilterRequest;
import com.fw.finora.DTO.request.CompanyStakeholderRequest;
import com.fw.finora.DTO.response.CompanyStakeholderResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyStakeholderUpdateRequest;
import com.fw.finora.DTO.util.CompanyStakeholderUtilDto;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.CompanyStakeholder;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.exception.ValidationException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.CompanyStakeholderSpecification;
import com.fw.finora.repository.ClientRepository;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.repository.CompanyStakeholderRepository;
import com.fw.finora.service.CompanyStakeholderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class CompanyStakeholderServiceImpl implements CompanyStakeholderService {

    private final CompanyStakeholderRepository repository;
    private final CompanyStakeholderUtilDto utilDto;
    private final CompanyRepository companyRepository;
    private final ClientRepository clientRepository;

    @Override
    public CompanyStakeholderResponse add(CompanyStakeholderRequest request) {
        Company company = findCompany(request.getCompanyId());
        Client client = findClient(request.getClientId());
        if (repository.existsByCompanyIdAndClientIdAndRoleAndDeletedAtIsNull(company.getId(), client.getId(), request.getRole())) {
            throw ValidationException.of("role", "stakeholder with same company, client and role already exists");
        }
        CompanyStakeholder entity = utilDto.requestToEntity(request);
        entity.setCompany(company);
        entity.setClient(client);
        entity.setRole(request.getRole());
        repository.save(entity);
        return CompanyStakeholderResponse.of(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyStakeholderResponse> getAll(CompanyStakeholderFilterRequest filter) {
        Pageable page = PaginateHelper.pageable(filter.getOffset(), filter.getLimit(), filter.getSortBy());
        Page<CompanyStakeholder> result = repository.findAll(CompanyStakeholderSpecification.build(filter), page);
        return new PageResponse<>(result.map(CompanyStakeholderResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyStakeholderResponse getById(Long id) {
        return CompanyStakeholderResponse.of(findById(id));
    }

    @Override
    public CompanyStakeholderResponse update(CompanyStakeholderUpdateRequest request) {
        CompanyStakeholder entity = findById(request.getId());
        if (request.getClientId() != null) {
            entity.setClient(findClient(request.getClientId()));
        }
        if (request.getRole() != null) entity.setRole(request.getRole());
        // check duplicate after update
        if (repository.existsByCompanyIdAndClientIdAndRoleAndDeletedAtIsNull(entity.getCompany().getId(), entity.getClient().getId(), entity.getRole())) {
            // if it's the same record, allow - need to ensure not false positive
            // simple check: if exists and not same id, throw. Since exists query doesn't exclude self, we do manual check
            // workaround: if duplicate exists but id is self, skip. We check via search
            long count = repository.findByCompanyIdAndDeletedAtIsNull(entity.getCompany().getId()).stream()
                    .filter(s -> s.getClient().getId().equals(entity.getClient().getId()) && s.getRole() == entity.getRole() && !s.getId().equals(entity.getId()) && s.getDeletedAt() == null)
                    .count();
            if (count > 0) throw ValidationException.of("role", "stakeholder with same company, client and role already exists");
        }
        repository.save(entity);
        return CompanyStakeholderResponse.of(entity);
    }

    @Override
    public void delete(Long id) {
        CompanyStakeholder entity = findById(id);
        entity.setDeletedAt(LocalDateTime.now());
        repository.save(entity);
    }

    private CompanyStakeholder findById(Long id) {
        CompanyStakeholder e = repository.findById(id).orElseThrow(() -> new CustomApiException("Stakeholder with given id " + id + " does not exist"));
        if (e.getDeletedAt() != null) throw new CustomApiException("Stakeholder with given id " + id + " does not exist");
        return e;
    }

    private Company findCompany(Long id) {
        Company c = companyRepository.findById(id).orElseThrow(() -> new CustomApiException("Company with given id " + id + " does not exist"));
        if (c.getDeletedAt() != null) throw new CustomApiException("Company with given id " + id + " does not exist");
        return c;
    }

    private Client findClient(Long id) {
        Client c = clientRepository.findById(id).orElseThrow(() -> new CustomApiException("Client with given id " + id + " does not exist"));
        if (c.getDeletedAt() != null) throw new CustomApiException("Client with given id " + id + " does not exist");
        return c;
    }
}
