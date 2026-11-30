package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.StakeholderRole;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CompanyStakeholderFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long companyId;
    private Long clientId;
    private StakeholderRole role;
}
