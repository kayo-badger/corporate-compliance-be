package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.service.ServiceStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ServiceFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long categoryId;
    private ServiceStatus status;
}
