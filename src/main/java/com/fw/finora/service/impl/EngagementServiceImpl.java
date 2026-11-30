package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.CompanyServiceFilterRequest;
import com.fw.finora.DTO.request.CompanyServiceRequest;
import com.fw.finora.DTO.response.CompanyServiceResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.CompanyServiceUpdateRequest;
import com.fw.finora.DTO.util.CompanyServiceUtilDto;
import com.fw.finora.entity.service.CompanyService;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.CompanyServiceSpecification;
import com.fw.finora.repository.CompanyServiceRepository;
import com.fw.finora.service.EngagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class EngagementServiceImpl implements EngagementService {

    private final CompanyServiceRepository companyServiceRepository;
    private final CompanyServiceUtilDto companyServiceUtilDto;

    @Override
    public CompanyServiceResponse addCompanyService(CompanyServiceRequest engagementRequest) {
        CompanyService engagement = companyServiceUtilDto.requestToEntity(engagementRequest);
        if (engagement.getStatus() == null) {
            engagement.setStatus(com.fw.finora.entity.service.CompanyServiceStatus.PENDING);
        }
        companyServiceRepository.save(engagement);
        return CompanyServiceResponse.of(engagement);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyServiceResponse> getAllCompanyServices(CompanyServiceFilterRequest engagementFilterRequest) {
        Pageable page = PaginateHelper.pageable(engagementFilterRequest.getOffset(), engagementFilterRequest.getLimit(), engagementFilterRequest.getSortBy());
        Page<CompanyService> engagements = companyServiceRepository.findAll(CompanyServiceSpecification.build(engagementFilterRequest), page);
        return new PageResponse<>(engagements.map(CompanyServiceResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyServiceResponse getCompanyServiceById(Long id) {
        return CompanyServiceResponse.of(findCompanyServiceById(id));
    }

    @Override
    public CompanyServiceResponse updateCompanyService(CompanyServiceUpdateRequest engagementUpdateRequest) {
        CompanyService engagement = findCompanyServiceById(engagementUpdateRequest.getId());
        companyServiceUtilDto.setUpdatedValue(engagement, engagementUpdateRequest);
        companyServiceRepository.save(engagement);
        return CompanyServiceResponse.of(engagement);
    }

    @Override
    public void deleteEngagement(Long id) {
        CompanyService engagement = findCompanyServiceById(id);
        engagement.setDeletedAt(LocalDateTime.now());
        companyServiceRepository.save(engagement);
    }

    private CompanyService findCompanyServiceById(Long id) {
        CompanyService engagement = companyServiceRepository.findById(id).orElseThrow(() -> new CustomApiException("Engagement with given id " + id + " does not exist"));
        if (engagement.getDeletedAt() != null) {
            throw new CustomApiException("Engagement with given id " + id + " does not exist");
        }
        return engagement;
    }
}
