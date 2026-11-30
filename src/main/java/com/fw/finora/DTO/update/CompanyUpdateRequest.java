package com.fw.finora.DTO.update;

import com.fw.finora.entity.CompanyType;
import com.fw.finora.entity.FiscalYearEnd;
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
public class CompanyUpdateRequest {

    @NotNull(message = " is required.")
    private Long id;

    private Long ownerId;

    private String registeredName;

    private CompanyType type;

    private String registrationNo;

    private String pan;

    private String vat;

    private FiscalYearEnd fiscalYearEnd;

    private LocalDate incorporationDate;

    private String websiteUrl;
}
