package com.fw.finora.DTO.update;

import com.fw.finora.entity.service.BillingFrequency;
import com.fw.finora.entity.service.DurationUnit;
import com.fw.finora.entity.service.FeeType;
import com.fw.finora.entity.service.GovernmentBody;
import com.fw.finora.entity.service.GovtFeeType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceUpdateRequest {

    @NotNull(message = "id is required.")
    private Long id;

    @Size(min = 2, max = 120, message = "name must be between 2 and 120 characters")
    private String name;

    private Long categoryId;

    @Size(max = 280, message = "description must not exceed 280 characters")
    private String description;

    private FeeType feeType;

    private Integer firmFee;

    private String currency;

    private GovtFeeType govtFeeType;

    private Integer govtFee;

    @Size(max = 500, message = "govtFeeNote must not exceed 500 characters")
    private String govtFeeNote;

    private BillingFrequency billingFrequency;

    private Integer typicalDurationMin;

    private Integer typicalDurationMax;

    private DurationUnit typicalDurationUnit;

    private GovernmentBody governmentBody;

}
