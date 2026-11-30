package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.CompanyLocation;
import com.fw.finora.entity.Province;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyLocationResponse {
    private Long id;
    private Long companyId;
    private Province province;
    private DistrictResponse district;
    private String municipalityWard;
    private String sector;
    private Boolean isPrimary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DistrictResponse {
        private Long id;
        private String name;
    }

    public static CompanyLocationResponse of(CompanyLocation e) {
        return CompanyLocationResponse.builder()
                .id(e.getId())
                .companyId(e.getCompany() != null ? e.getCompany().getId() : null)
                .province(e.getProvince())
                .district(e.getDistrict() != null ? DistrictResponse.builder().id(e.getDistrict().getId()).name(e.getDistrict().getName()).build() : null)
                .municipalityWard(e.getMunicipalityWard())
                .sector(e.getSector())
                .isPrimary(e.getIsPrimary())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
