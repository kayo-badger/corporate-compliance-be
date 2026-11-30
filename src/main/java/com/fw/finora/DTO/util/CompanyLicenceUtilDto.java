package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.CompanyLicenceRequest;
import com.fw.finora.DTO.update.CompanyLicenceUpdateRequest;
import com.fw.finora.entity.CompanyLicence;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class CompanyLicenceUtilDto implements CommonUtilDto<CompanyLicence, CompanyLicenceRequest, CompanyLicenceUpdateRequest> {

    @Override
    public CompanyLicence requestToEntity(CompanyLicenceRequest request) {
        return CompanyLicence.builder()
                .name(request.getName())
                .number(request.getNumber())
                .expiryDateBs(request.getExpiryDateBs())
                .build();
    }

    @Override
    public void setUpdatedValue(CompanyLicence entity, CompanyLicenceUpdateRequest update) {
        if (StringUtils.hasText(update.getName())) entity.setName(update.getName().trim());
        if (StringUtils.hasText(update.getNumber())) entity.setNumber(update.getNumber().trim());
        if (update.getExpiryDateBs() != null) entity.setExpiryDateBs(update.getExpiryDateBs());
    }
}
