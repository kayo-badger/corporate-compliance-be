package com.fw.finora.DTO.update;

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
public class CompanyStakeholderUpdateRequest {
    @NotNull(message = "id is required")
    private Long id;
    private Long clientId;
    private StakeholderRole role;
}
