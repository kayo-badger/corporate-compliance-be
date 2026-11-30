package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.ServiceRequest;
import com.fw.finora.DTO.update.ServiceUpdateRequest;
import com.fw.finora.entity.ServiceCategory;
import com.fw.finora.entity.service.FeeType;
import com.fw.finora.entity.service.GovtFeeType;
import com.fw.finora.entity.service.Service;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.exception.ValidationException;
import com.fw.finora.repository.ServiceCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class ServiceUtilDto implements CommonUtilDto<Service, ServiceRequest, ServiceUpdateRequest> {

    private static final String DEFAULT_CURRENCY = "NPR";

    private final ServiceCategoryRepository serviceCategoryRepository;

    @Override
    public Service requestToEntity(ServiceRequest request) {
        Service service = Service.builder()
                .name(request.getName())
                .category(findCategory(request.getCategoryId()))
                .description(request.getDescription())
                .feeType(request.getFeeType())
                .firmFee(request.getFirmFee())
                .currency(StringUtils.hasText(request.getCurrency()) ? request.getCurrency() : DEFAULT_CURRENCY)
                .govtFeeType(request.getGovtFeeType())
                .govtFee(request.getGovtFee())
                .govtFeeNote(request.getGovtFeeNote())
                .billingFrequency(request.getBillingFrequency())
                .typicalDurationMin(request.getTypicalDurationMin())
                .typicalDurationMax(request.getTypicalDurationMax())
                .typicalDurationUnit(request.getTypicalDurationUnit())
                .governmentBody(request.getGovernmentBody())
                .build();

        validateFeeState(service);
        return service;
    }

    @Override
    public void setUpdatedValue(Service service, ServiceUpdateRequest updateRequest) {
        if (StringUtils.hasText(updateRequest.getName())) {
            service.setName(updateRequest.getName().trim());
        }
        if (updateRequest.getCategoryId() != null) {
            service.setCategory(findCategory(updateRequest.getCategoryId()));
        }
        if (updateRequest.getDescription() != null) {
            service.setDescription(updateRequest.getDescription());
        }
        if (StringUtils.hasText(updateRequest.getCurrency())) {
            service.setCurrency(updateRequest.getCurrency());
        }
        if (updateRequest.getGovtFeeNote() != null) {
            service.setGovtFeeNote(updateRequest.getGovtFeeNote());
        }
        if (updateRequest.getBillingFrequency() != null) {
            service.setBillingFrequency(updateRequest.getBillingFrequency());
        }
        if (updateRequest.getTypicalDurationMin() != null) {
            service.setTypicalDurationMin(updateRequest.getTypicalDurationMin());
        }
        if (updateRequest.getTypicalDurationMax() != null) {
            service.setTypicalDurationMax(updateRequest.getTypicalDurationMax());
        }
        if (updateRequest.getTypicalDurationUnit() != null) {
            service.setTypicalDurationUnit(updateRequest.getTypicalDurationUnit());
        }
        if (updateRequest.getGovernmentBody() != null) {
            service.setGovernmentBody(updateRequest.getGovernmentBody());
        }

        applyFirmFee(service, updateRequest);
        applyGovtFee(service, updateRequest);

        validateFeeState(service);
    }

    private void applyFirmFee(Service service, ServiceUpdateRequest updateRequest) {
        if (updateRequest.getFeeType() != null) {
            service.setFeeType(updateRequest.getFeeType());
            if (updateRequest.getFeeType() != FeeType.FIXED) {
                service.setFirmFee(null);
            }
        }
        if (updateRequest.getFirmFee() != null) {
            service.setFirmFee(updateRequest.getFirmFee());
        }
    }

    private void applyGovtFee(Service service, ServiceUpdateRequest updateRequest) {
        if (updateRequest.getGovtFeeType() != null) {
            service.setGovtFeeType(updateRequest.getGovtFeeType());
            if (updateRequest.getGovtFeeType() != GovtFeeType.FIXED) {
                service.setGovtFee(null);
            }
        }
        if (updateRequest.getGovtFee() != null) {
            service.setGovtFee(updateRequest.getGovtFee());
        }
    }

    private ServiceCategory findCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        ServiceCategory category = serviceCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new CustomApiException("Service category with given id " + categoryId + " does not exist"));
        if (category.getDeletedAt() != null) {
            throw new CustomApiException("Service category with given id " + categoryId + " does not exist");
        }
        return category;
    }

    private void validateFeeState(Service service) {
        if (service.getFeeType() == FeeType.FIXED && service.getFirmFee() == null) {
            throw ValidationException.of("firmFee", "is required when feeType is FIXED");
        }
        if (service.getFeeType() != null && service.getFeeType() != FeeType.FIXED && service.getFirmFee() != null) {
            throw ValidationException.of("firmFee", "must be null unless feeType is FIXED");
        }
        if (service.getGovtFeeType() == GovtFeeType.FIXED && service.getGovtFee() == null) {
            throw ValidationException.of("govtFee", "is required when govtFeeType is FIXED");
        }
        if (service.getGovtFeeType() != null && service.getGovtFeeType() != GovtFeeType.FIXED && service.getGovtFee() != null) {
            throw ValidationException.of("govtFee", "must be null unless govtFeeType is FIXED");
        }
    }
}
