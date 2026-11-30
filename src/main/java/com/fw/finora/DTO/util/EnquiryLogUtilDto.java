package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.EnquiryLogRequest;
import com.fw.finora.DTO.update.EnquiryLogUpdateRequest;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.service.EnquiryLog;
import com.fw.finora.entity.service.Service;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.repository.AppUserRepository;
import com.fw.finora.repository.ServiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class EnquiryLogUtilDto implements CommonUtilDto<EnquiryLog, EnquiryLogRequest, EnquiryLogUpdateRequest> {

    private final ServiceRepository serviceRepository;
    private final AppUserRepository appUserRepository;

    @Override
    public EnquiryLog requestToEntity(EnquiryLogRequest request) {
        return EnquiryLog.builder()
                .contactName(request.getContactName())
                .contactEmail(request.getContactEmail())
                .contactPhone(request.getContactPhone())
                .contactAddress(request.getContactAddress())
                .service(findService(request.getServiceId()))
                .assignedStaff(findStaff(request.getAssignedStaffId()))
                .description(request.getDescription())
                .status(request.getStatus() != null ? request.getStatus() : com.fw.finora.entity.service.EnquiryLogStatus.PENDING)
                .build();
    }

    @Override
    public void setUpdatedValue(EnquiryLog entity, EnquiryLogUpdateRequest updateRequest) {
        if (StringUtils.hasText(updateRequest.getContactName())) {
            entity.setContactName(updateRequest.getContactName());
        }
        if (StringUtils.hasText(updateRequest.getContactEmail())) {
            entity.setContactEmail(updateRequest.getContactEmail());
        }
        if (StringUtils.hasText(updateRequest.getContactPhone())) {
            entity.setContactPhone(updateRequest.getContactPhone());
        }
        if (StringUtils.hasText(updateRequest.getContactAddress())) {
            entity.setContactAddress(updateRequest.getContactAddress());
        }
        if (updateRequest.getServiceId() != null) {
            entity.setService(findService(updateRequest.getServiceId()));
        }
        if (updateRequest.getAssignedStaffId() != null) {
            entity.setAssignedStaff(findStaff(updateRequest.getAssignedStaffId()));
        }
        if (StringUtils.hasText(updateRequest.getDescription())) {
            entity.setDescription(updateRequest.getDescription());
        }

    }

    private Service findService(Long serviceId) {
        if (serviceId == null) {
            return null;
        }
        Service service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new CustomApiException("Service with given id " + serviceId + " does not exist"));
        if (service.getDeletedAt() != null) {
            throw new CustomApiException("Service with given id " + serviceId + " does not exist");
        }
        return service;
    }

    private AppUser findStaff(Long staffId) {
        if (staffId == null) {
            return null;
        }
        return appUserRepository.findById(staffId)
                .orElseThrow(() -> new CustomApiException("Staff with given id " + staffId + " does not exist"));
    }
}
