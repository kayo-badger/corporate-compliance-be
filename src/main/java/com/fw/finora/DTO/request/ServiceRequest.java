package com.fw.finora.DTO.request;

import com.fw.finora.entity.service.BillingFrequency;
import com.fw.finora.entity.service.DurationUnit;
import com.fw.finora.entity.service.FeeType;
import com.fw.finora.entity.service.GovernmentBody;
import com.fw.finora.entity.service.GovtFeeType;
import jakarta.validation.constraints.NotBlank;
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
public class ServiceRequest {

    @NotBlank(message = "name is required.")
    @Size(min = 2, max = 120, message = "name must be between 2 and 120 characters")
    private String name;

    @NotNull(message = "categoryId is required.")
    private Long categoryId;

    @Size(max = 300, message = "description must not exceed 300 characters")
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

    private Integer sortOrder;
}
