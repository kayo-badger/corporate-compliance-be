package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.service.EnquiryLogStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class EnquiryLogFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long serviceId;
    private Long assignedStaffId;
    private EnquiryLogStatus status;
}
