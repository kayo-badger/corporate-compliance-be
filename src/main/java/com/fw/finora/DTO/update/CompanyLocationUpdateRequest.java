package com.fw.finora.DTO.update;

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
public class CompanyLocationUpdateRequest {
    @NotNull(message = "id is required")
    private Long id;
    private Province province;
    private Long districtId;
    private String municipalityWard;
    private String sector;
    private Boolean isPrimary;
}
