package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.CompanyType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CompanyFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long owner;
    private CompanyType type;
}
