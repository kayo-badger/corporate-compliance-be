package com.fw.finora.DTO.update;

import jakarta.validation.constraints.Email;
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
public class EnquiryLogUpdateRequest {

    @NotNull(message = "id is required.")
    private Long id;

    @Size(max = 120, message = "contactName must not exceed 120 characters")
    private String contactName;

    @Email(message = "contactEmail must be a valid email")
    @Size(max = 150, message = "contactEmail must not exceed 150 characters")
    private String contactEmail;

    @Size(max = 30, message = "contactPhone must not exceed 30 characters")
    private String contactPhone;

    @Size(max = 300, message = "contactAddress must not exceed 300 characters")
    private String contactAddress;

    private Long serviceId;

    private Long assignedStaffId;

    @Size(max = 1000, message = "description must not exceed 1000 characters")
    private String description;
}
