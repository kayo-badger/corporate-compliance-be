package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.CompanyType;
import com.fw.finora.entity.FiscalYearEnd;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyResponse {
    private Long id;
    private Long ownerId;
    private String ownerName;
    private String registeredName;
    private CompanyType type;
    private String registrationNo;
    private String pan;
    private String vat;
    private FiscalYearEnd fiscalYearEnd;
    private LocalDate incorporationDate;
    private String websiteUrl;

    public static CompanyResponse of(Company company) {
        return CompanyResponse.builder()
                .id(company.getId())
                .ownerId(company.getOwner() != null ? company.getOwner().getId() : null)
                .ownerName(company.getOwner() != null ? company.getOwner().getFullName() : null)
                .registeredName(company.getRegisteredName())
                .type(company.getCompanyType())
                .registrationNo(company.getRegistrationNo())
                .pan(company.getPan())
                .vat(company.getVat())
                .fiscalYearEnd(company.getFiscalYearEnd())
                .incorporationDate(company.getIncorporationDate())
                .websiteUrl(company.getWebsiteUrl())
                .build();
    }
}
