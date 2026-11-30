package com.fw.finora.DTO.request;

import com.fw.finora.entity.StakeholderRole;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyStakeholderRequest {
    @NotNull(message = "companyId is required")
    private Long companyId;
    @NotNull(message = "clientId is required")
    private Long clientId;
    @NotNull(message = "role is required")
    private StakeholderRole role;
}
