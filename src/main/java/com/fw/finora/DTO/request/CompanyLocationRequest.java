package com.fw.finora.DTO.request;

import com.fw.finora.entity.Province;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyLocationRequest {
    @NotNull(message = "companyId is required")
    private Long companyId;
    private Province province;
    private Long districtId;
    private String municipalityWard;
    private String sector;
    private Boolean isPrimary;
}
