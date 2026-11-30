package com.fw.finora.DTO.request;

import com.fw.finora.entity.CompanyType;
import com.fw.finora.entity.FiscalYearEnd;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRequest {

    @NotNull(message = " is required")
    private Long ownerId;

    @NotBlank(message = " is required")
    private String registeredName;

    @NotNull(message = " is required")
    private CompanyType type;

    @NotBlank(message = " is required")
    private String registrationNo;

    private String pan;

    private String vat;

    @NotNull(message = " is required")
    private FiscalYearEnd fiscalYearEnd;

    private LocalDate incorporationDate;

    private String websiteUrl;
}
