package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.service.EnquiryLog;
import com.fw.finora.entity.service.EnquiryLogStatus;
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
public class EnquiryLogResponse {
    private Long id;
    private String contactName;
    private String contactEmail;
    private String contactPhone;
    private String contactAddress;
    private Long serviceId;
    private String serviceName;
    private Long assignedStaffId;
    private String assignedStaffName;
    private String description;
    private EnquiryLogStatus status;

    public static EnquiryLogResponse of(EnquiryLog log) {
        return EnquiryLogResponse.builder()
                .id(log.getId())
                .contactName(log.getContactName())
                .contactEmail(log.getContactEmail())
                .contactPhone(log.getContactPhone())
                .contactAddress(log.getContactAddress())
                .serviceId(log.getService() != null ? log.getService().getId() : null)
                .serviceName(log.getService() != null ? log.getService().getName() : null)
                .assignedStaffId(log.getAssignedStaff() != null ? log.getAssignedStaff().getId() : null)
                .assignedStaffName(log.getAssignedStaff() != null ? log.getAssignedStaff().getFirstName() + " " + log.getAssignedStaff().getLastName() : null)
                .description(log.getDescription())
                .status(log.getStatus())
                .build();
    }
}
