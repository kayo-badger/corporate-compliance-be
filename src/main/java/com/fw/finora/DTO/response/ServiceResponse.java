package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.service.BillingFrequency;
import com.fw.finora.entity.service.DurationUnit;
import com.fw.finora.entity.service.FeeType;
import com.fw.finora.entity.service.GovernmentBody;
import com.fw.finora.entity.service.GovtFeeType;
import com.fw.finora.entity.service.Service;
import com.fw.finora.entity.service.ServiceStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ServiceResponse {
    private Long id;
    private String name;
    private ServiceCategoryResponse category;
    private String description;
    private ServiceStatus status;
    private FeeType feeType;
    private Integer firmFee;
    private String currency;
    private GovtFeeType govtFeeType;
    private Integer govtFee;
    private String govtFeeNote;
    private BillingFrequency billingFrequency;
    private Integer typicalDurationMin;
    private Integer typicalDurationMax;
    private DurationUnit typicalDurationUnit;
    private GovernmentBody governmentBody;
    private Integer sortOrder;

    public static ServiceResponse of(Service service) {
        return ServiceResponse.builder()
                .id(service.getId())
                .name(service.getName())
                .category(service.getCategory() != null ? ServiceCategoryResponse.of(service.getCategory()) : null)
                .description(service.getDescription())
                .status(service.getStatus())
                .feeType(service.getFeeType())
                .firmFee(service.getFirmFee())
                .currency(service.getCurrency())
                .govtFeeType(service.getGovtFeeType())
                .govtFee(service.getGovtFee())
                .govtFeeNote(service.getGovtFeeNote())
                .billingFrequency(service.getBillingFrequency())
                .typicalDurationMin(service.getTypicalDurationMin())
                .typicalDurationMax(service.getTypicalDurationMax())
                .typicalDurationUnit(service.getTypicalDurationUnit())
                .governmentBody(service.getGovernmentBody())
                .build();
    }
}
