package com.fw.finora.DTO.update;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyLicenceUpdateRequest {
    @NotNull(message = "id is required")
    private Long id;
    private String name;
    private String number;
    private String expiryDateBs;
}
