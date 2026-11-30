package com.fw.finora.DTO.filterRequest;

import com.fw.finora.DTO.filterRequest.common.BaseFilterRequest;
import com.fw.finora.entity.service.InteractionChannel;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class LogInteractionFilterRequest extends BaseFilterRequest {
    private Long id;
    private Long clientId;
    private InteractionChannel channel;
}
