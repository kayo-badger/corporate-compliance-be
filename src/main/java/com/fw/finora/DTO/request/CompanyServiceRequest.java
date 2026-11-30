package com.fw.finora.DTO.request;

import com.fw.finora.entity.service.CompanyPriority;
import com.fw.finora.entity.service.CompanyServiceStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyServiceRequest {

    @NotNull(message = "companyId is required.")
    private Long companyId;

    @NotNull(message = "serviceId is required.")
    private Long serviceId;

    private Long assignedStaffId;

    private LocalDate startDate;

    private CompanyServiceStatus status;

    private CompanyPriority priority;

}
