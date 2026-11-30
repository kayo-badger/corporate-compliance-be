package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.Province;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CompanyLocationFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long companyId;
    private Province province;
    private Long districtId;
    private String sector;
    private Boolean isPrimary;
}
