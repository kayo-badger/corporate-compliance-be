package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyProfileResponse {
    private Long companyId;
    private CoreResponse core;
    private ContactResponse contact;
    private RegistrationResponse registration;
    private TaxAndFilingsResponse taxAndFilings;
    private ScaleResponse scale;
    private BrandResponse brand;
    private List<CompanyLocationResponse> locations;
    private List<CompanyLicenceResponse> licences;
    private List<CompanyStakeholderResponse> stakeholders;
    private List<CompanyNoteResponse> notes;
    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CoreResponse {
        private Long ownerId;
        private String ownerName;
        private String registeredName;
        private CompanyType companyType;
        private String registrationNo;
        private String pan;
        private String vat;
        private FiscalYearEnd fiscalYearEnd;
        private LocalDate incorporationDate;
        private String websiteUrl;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ContactResponse {
        private String officePhone;
        private String whatsapp;
        private String email;
        private String contactPerson;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RegistrationResponse {
        private String authority;
        private String office;
        private String registrationDateBs;
        private CompanyStatus status;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TaxAndFilingsResponse {
        private String lastFiscalYearAudited;
        private String lastAnnualReturnFiled;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ScaleResponse {
        private BigDecimal paidUpCapital;
        private String currency;
        private TurnoverBand turnoverBand;
        private EmployeeBand employeeBand;
        private Boolean socialSecurityRegistered;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BrandResponse {
        private String websiteUrl;
        private String facebookPageUrl;
        private String logoUrl;
        private List<String> brandColors;
    }

    public static CompanyProfileResponse of(Company company,
                                             List<CompanyLocationResponse> locations,
                                             List<CompanyLicenceResponse> licences,
                                             List<CompanyStakeholderResponse> stakeholders,
                                             List<CompanyNoteResponse> notes) {
        List<String> colors = null;
        if (company.getBrandColors() != null && !company.getBrandColors().isBlank()) {
            colors = Arrays.stream(company.getBrandColors().split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
            if (colors.isEmpty()) colors = null;
        }
        return CompanyProfileResponse.builder()
                .companyId(company.getId())
                .core(CoreResponse.builder()
                        .ownerId(company.getOwner() != null ? company.getOwner().getId() : null)
                        .ownerName(company.getOwner() != null ? company.getOwner().getFullName() : null)
                        .registeredName(company.getRegisteredName())
                        .companyType(company.getCompanyType())
                        .registrationNo(company.getRegistrationNo())
                        .pan(company.getPan())
                        .vat(company.getVat())
                        .fiscalYearEnd(company.getFiscalYearEnd())
                        .incorporationDate(company.getIncorporationDate())
                        .websiteUrl(company.getWebsiteUrl())
                        .build())
                .contact(ContactResponse.builder()
                        .officePhone(company.getOfficePhone())
                        .whatsapp(company.getWhatsapp())
                        .email(company.getEmail())
                        .contactPerson(company.getContactPerson())
                        .build())
                .registration(RegistrationResponse.builder()
                        .authority(company.getRegisteringAuthority())
                        .office(company.getRegisteringOffice())
                        .registrationDateBs(company.getRegistrationDateBs())
                        .status(company.getCompanyStatus())
                        .build())
                .taxAndFilings(TaxAndFilingsResponse.builder()
                        .lastFiscalYearAudited(company.getLastFyAudited())
                        .lastAnnualReturnFiled(company.getLastAnnualReturnFiled())
                        .build())
                .scale(ScaleResponse.builder()
                        .paidUpCapital(company.getPaidUpCapital())
                        .currency(company.getCurrency())
                        .turnoverBand(company.getTurnoverBand())
                        .employeeBand(company.getEmployeeBand())
                        .socialSecurityRegistered(company.getSocialSecurityRegistered())
                        .build())
                .brand(BrandResponse.builder()
                        .websiteUrl(company.getWebsiteUrl())
                        .facebookPageUrl(company.getFacebookPageUrl())
                        .logoUrl(company.getLogoUrl())
                        .brandColors(colors)
                        .build())
                .locations(locations != null ? locations : Collections.emptyList())
                .licences(licences != null ? licences : Collections.emptyList())
                .stakeholders(stakeholders != null ? stakeholders : Collections.emptyList())
                .notes(notes != null ? notes : Collections.emptyList())
                .updatedAt(company.getUpdatedAt())
                .build();
    }
}
