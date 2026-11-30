package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CompanyLicenceFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long companyId;
    private String expiryFrom;
    private String expiryTo;
}
