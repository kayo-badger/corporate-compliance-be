package com.fw.finora.DTO.request;

import com.fw.finora.entity.service.EnquiryLogStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnquiryLogStatusUpdateRequest {

    @NotNull(message = "id is required.")
    private Long id;

    @NotNull(message = "status is required.")
    private EnquiryLogStatus status;
}
