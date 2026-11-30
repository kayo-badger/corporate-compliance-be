package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.CompanyRequest;
import com.fw.finora.DTO.update.CompanyUpdateRequest;
import com.fw.finora.entity.Company;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class CompanyUtilDto implements CommonUtilDto<Company, CompanyRequest, CompanyUpdateRequest> {

    @Override
    public Company requestToEntity(CompanyRequest companyRequest) {
        return Company.builder()
                .registeredName(companyRequest.getRegisteredName())
                .companyType(companyRequest.getType())
                .registrationNo(companyRequest.getRegistrationNo())
                .pan(companyRequest.getPan())
                .vat(companyRequest.getVat())
                .fiscalYearEnd(companyRequest.getFiscalYearEnd())
                .incorporationDate(companyRequest.getIncorporationDate())
                .websiteUrl(companyRequest.getWebsiteUrl())
                .build();
    }

    @Override
    public void setUpdatedValue(Company company, CompanyUpdateRequest updateRequest) {
        if (StringUtils.hasText(updateRequest.getRegisteredName())) {
            company.setRegisteredName(updateRequest.getRegisteredName());
        }
        if (updateRequest.getType() != null) {
            company.setCompanyType(updateRequest.getType());
        }
        if (StringUtils.hasText(updateRequest.getRegistrationNo())) {
            company.setRegistrationNo(updateRequest.getRegistrationNo());
        }
        if (StringUtils.hasText(updateRequest.getPan())) {
            company.setPan(updateRequest.getPan());
        }
        if (StringUtils.hasText(updateRequest.getVat())) {
            company.setVat(updateRequest.getVat());
        }
        if (updateRequest.getFiscalYearEnd() != null) {
            company.setFiscalYearEnd(updateRequest.getFiscalYearEnd());
        }
        if (updateRequest.getIncorporationDate() != null) {
            company.setIncorporationDate(updateRequest.getIncorporationDate());
        }
        if (StringUtils.hasText(updateRequest.getWebsiteUrl())) {
            company.setWebsiteUrl(updateRequest.getWebsiteUrl());
        }
    }
}
