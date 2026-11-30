package com.fw.finora.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "company")
public class Company extends CreateInfo {
    @Id
    @SequenceGenerator(name = "company_sequence", sequenceName = "company_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "company_sequence")
    @Column(name = "id")
    private Long id;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt"})
    @NotNull(message = "owner required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner", referencedColumnName = "id")
    private Client owner;

    @NotBlank(message = "registeredName required")
    @Column(name = "registered_name")
    private String registeredName;

    @NotNull(message = "type required")
    @Column(name = "company_type")
    @Enumerated(EnumType.STRING)
    private CompanyType companyType;

    @Column(name = "registration_no")
    private String registrationNo;

    @Column(name = "pan")
    private String pan;

    @Column(name = "vat")
    private String vat;

    @Enumerated(EnumType.STRING)
    @Column(name = "fiscal_year_end")
    private FiscalYearEnd fiscalYearEnd;

    @Column(name = "incorporation_date")
    private LocalDate incorporationDate;

    @Column(name = "website_url")
    private String websiteUrl;

    // Contact
    @Column(name = "office_phone")
    private String officePhone;

    @Column(name = "whatsapp")
    private String whatsapp;

    @Column(name = "email")
    private String email;

    @Column(name = "contact_person")
    private String contactPerson;

    // Registration and authority
    @Column(name = "registering_authority")
    private String registeringAuthority;

    @Column(name = "registering_office")
    private String registeringOffice;

    @Column(name = "registration_date_bs")
    private String registrationDateBs;

    @Enumerated(EnumType.STRING)
    @Column(name = "company_status")
    private CompanyStatus companyStatus;

    // Tax and filings
    @Column(name = "last_fy_audited")
    private String lastFyAudited;

    @Column(name = "last_annual_return_filed")
    private String lastAnnualReturnFiled;

    // Scale
    @Column(name = "paid_up_capital")
    private BigDecimal paidUpCapital;

    @Column(name = "currency")
    @Builder.Default
    private String currency = "NPR";

    @Enumerated(EnumType.STRING)
    @Column(name = "turnover_band")
    private TurnoverBand turnoverBand;

    @Enumerated(EnumType.STRING)
    @Column(name = "employee_band")
    private EmployeeBand employeeBand;

    @Column(name = "social_security_registered")
    private Boolean socialSecurityRegistered;

    // Brand and web
    @Column(name = "facebook_page_url")
    private String facebookPageUrl;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(name = "brand_colors")
    private String brandColors;
}
