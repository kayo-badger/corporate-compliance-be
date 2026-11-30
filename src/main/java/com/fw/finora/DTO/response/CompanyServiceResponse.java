package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.service.CompanyPriority;
import com.fw.finora.entity.service.CompanyService;
import com.fw.finora.entity.service.CompanyServiceStatus;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyServiceResponse {
    private Long id;
    private Long companyId;
    private String companyName;
    private Long serviceId;
    private String serviceName;
    private Integer agreedFee;
    private Integer catalogueFirmFee;
    private Long assignedStaffId;
    private String assignedStaffName;
    private CompanyServiceStatus status;
    private CompanyPriority priority;
    private LocalDate startDate;
    private LocalDateTime completedAt;

    public static CompanyServiceResponse of(CompanyService engagement) {
        return CompanyServiceResponse.builder()
                .id(engagement.getId())
                .companyId(engagement.getCompany() != null ? engagement.getCompany().getId() : null)
                .companyName(engagement.getCompany() != null ? engagement.getCompany().getRegisteredName() : null)
                .serviceId(engagement.getService() != null ? engagement.getService().getId() : null)
                .serviceName(engagement.getService() != null ? engagement.getService().getName() : null)
                .catalogueFirmFee(engagement.getService() != null ? engagement.getService().getFirmFee() : null)
                .assignedStaffId(engagement.getAssignedStaff() != null ? engagement.getAssignedStaff().getId() : null)
                .assignedStaffName(engagement.getAssignedStaff() != null ? engagement.getAssignedStaff().getFirstName() + " " + engagement.getAssignedStaff().getLastName() : null)
                .status(engagement.getStatus())
                .startDate(engagement.getStartDate())
                .priority(engagement.getPriority())
                .completedAt(engagement.getCompletedAt())
                .build();
    }
}
