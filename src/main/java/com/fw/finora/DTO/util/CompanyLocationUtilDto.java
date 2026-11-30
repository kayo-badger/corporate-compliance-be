package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.CompanyLocationRequest;
import com.fw.finora.DTO.update.CompanyLocationUpdateRequest;
import com.fw.finora.entity.CompanyLocation;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class CompanyLocationUtilDto implements CommonUtilDto<CompanyLocation, CompanyLocationRequest, CompanyLocationUpdateRequest> {

    @Override
    public CompanyLocation requestToEntity(CompanyLocationRequest request) {
        return CompanyLocation.builder()
                .province(request.getProvince())
                .municipalityWard(request.getMunicipalityWard())
                .sector(request.getSector())
                .isPrimary(Boolean.TRUE.equals(request.getIsPrimary()))
                .build();
    }

    @Override
    public void setUpdatedValue(CompanyLocation entity, CompanyLocationUpdateRequest update) {
        if (update.getProvince() != null) entity.setProvince(update.getProvince());
        if (update.getMunicipalityWard() != null) entity.setMunicipalityWard(update.getMunicipalityWard());
        if (update.getSector() != null) entity.setSector(update.getSector());
        if (update.getIsPrimary() != null) entity.setIsPrimary(update.getIsPrimary());
        // district handled in service
    }

    public void setUpdatedValueWithStrings(CompanyLocation entity, CompanyLocationUpdateRequest update, String ward, String sector) {
        if (StringUtils.hasText(ward)) entity.setMunicipalityWard(ward);
        if (StringUtils.hasText(sector)) entity.setSector(sector);
    }
}
