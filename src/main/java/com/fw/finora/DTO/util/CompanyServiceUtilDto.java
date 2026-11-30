package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.CompanyServiceRequest;
import com.fw.finora.DTO.update.CompanyServiceUpdateRequest;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.service.CompanyService;
import com.fw.finora.entity.service.Service;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.repository.AppUserRepository;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.repository.ServiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CompanyServiceUtilDto implements CommonUtilDto<CompanyService, CompanyServiceRequest, CompanyServiceUpdateRequest> {

    private final CompanyRepository companyRepository;
    private final ServiceRepository serviceRepository;
    private final AppUserRepository appUserRepository;

    @Override
    public CompanyService requestToEntity(CompanyServiceRequest request) {
        Company company = findCompany(request.getCompanyId());
        Service service = findService(request.getServiceId());
        return CompanyService.builder()
                .company(company)
                .service(service)
                .assignedStaff(findStaff(request.getAssignedStaffId()))
                .startDate(request.getStartDate())
                .status(request.getStatus())
                .priority(request.getPriority())
                .build();
    }

    @Override
    public void setUpdatedValue(CompanyService engagement, CompanyServiceUpdateRequest updateRequest) {
        if (updateRequest.getCompanyId() != null) {
            engagement.setCompany(findCompany(updateRequest.getCompanyId()));
        }
        if (updateRequest.getServiceId() != null) {
            engagement.setService(findService(updateRequest.getServiceId()));
        }
        if (updateRequest.getAssignedStaffId() != null) {
            engagement.setAssignedStaff(findStaff(updateRequest.getAssignedStaffId()));
        }
        if (updateRequest.getStartDate() != null) {
            engagement.setStartDate(updateRequest.getStartDate());
        }
        if (updateRequest.getCompletedAt() != null) {
            engagement.setCompletedAt(updateRequest.getCompletedAt());
        }
        if (updateRequest.getStatus() != null) {
            engagement.setStatus(updateRequest.getStatus());
        }

        if (updateRequest.getPriority() != null) {
            engagement.setPriority(updateRequest.getPriority());
        }
    }

    public AppUser findStaff(Long staffId) {
        if (staffId == null) {
            return null;
        }
        return appUserRepository.findById(staffId)
                .orElseThrow(() -> new CustomApiException("Staff with given id " + staffId + " does not exist"));
    }

    private Company findCompany(Long companyId) {
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new CustomApiException("Company with given id " + companyId + " does not exist"));
    }

    private Service findService(Long serviceId) {
        Service service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new CustomApiException("Service with given id " + serviceId + " does not exist"));
        if (service.getDeletedAt() != null) {
            throw new CustomApiException("Service with given id " + serviceId + " does not exist");
        }
        return service;
    }
}
