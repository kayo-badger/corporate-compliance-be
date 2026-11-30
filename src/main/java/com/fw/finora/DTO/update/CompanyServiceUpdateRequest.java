package com.fw.finora.DTO.update;

import com.fw.finora.entity.service.CompanyPriority;
import com.fw.finora.entity.service.CompanyServiceStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyServiceUpdateRequest {

    @NotNull(message = "id is required.")
    private Long id;

    private Long companyId;

    private Long serviceId;

    private Long assignedStaffId;

    private LocalDate startDate;

    private LocalDateTime completedAt;

    private CompanyServiceStatus status;

    private CompanyPriority priority;
}
