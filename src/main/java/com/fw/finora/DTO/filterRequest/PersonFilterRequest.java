package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.ClientStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class PersonFilterRequest extends BaseFilterRequest {
    private Long id;
    private ClientStatus status;
    private Long district;
    private Long relationshipOwner;
}
