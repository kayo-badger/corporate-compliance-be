package com.fw.finora.DTO.request;

import com.fw.finora.entity.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyProfileUpdateRequest {
    @NotNull(message = "companyId is required")
    private Long companyId;
    private CorePatch core;
    private ContactPatch contact;
    private RegistrationPatch registration;
    private TaxPatch taxAndFilings;
    private ScalePatch scale;
    private BrandPatch brand;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CorePatch {
        private Long ownerId;
        private String registeredName;
        private CompanyType companyType;
        private String registrationNo;
        private String pan;
        private String vat;
        private FiscalYearEnd fiscalYearEnd;
        private java.time.LocalDate incorporationDate;
        private String websiteUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContactPatch {
        private String officePhone;
        private String whatsapp;
        private String email;
        private String contactPerson;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegistrationPatch {
        private String authority;
        private String office;
        private String registrationDateBs;
        private CompanyStatus status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TaxPatch {
        private String lastFiscalYearAudited;
        private String lastAnnualReturnFiled;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScalePatch {
        private BigDecimal paidUpCapital;
        private String currency;
        private TurnoverBand turnoverBand;
        private EmployeeBand employeeBand;
        private Boolean socialSecurityRegistered;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BrandPatch {
        private String websiteUrl;
        private String facebookPageUrl;
        private String logoUrl;
        private List<String> brandColors;
    }
}
