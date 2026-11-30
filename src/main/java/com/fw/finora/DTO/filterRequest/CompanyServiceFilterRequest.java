package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.service.CompanyServiceStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CompanyServiceFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long company;
    private Long service;
    private Long assignedStaff;
    private CompanyServiceStatus status;
}
