package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.CompanyLicence;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyLicenceResponse {
    private Long id;
    private Long companyId;
    private String name;
    private String number;
    private String expiryDateBs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static CompanyLicenceResponse of(CompanyLicence e) {
        return CompanyLicenceResponse.builder()
                .id(e.getId())
                .companyId(e.getCompany() != null ? e.getCompany().getId() : null)
                .name(e.getName())
                .number(e.getNumber())
                .expiryDateBs(e.getExpiryDateBs())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
