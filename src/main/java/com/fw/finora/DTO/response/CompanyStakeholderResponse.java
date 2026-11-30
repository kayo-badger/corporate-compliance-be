package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.CompanyStakeholder;
import com.fw.finora.entity.StakeholderRole;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyStakeholderResponse {
    private Long id;
    private Long companyId;
    private ClientInfo client;
    private StakeholderRole role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClientInfo {
        private Long id;
        private String fullName;
    }

    public static CompanyStakeholderResponse of(CompanyStakeholder e) {
        return CompanyStakeholderResponse.builder()
                .id(e.getId())
                .companyId(e.getCompany() != null ? e.getCompany().getId() : null)
                .client(e.getClient() != null ? ClientInfo.builder().id(e.getClient().getId()).fullName(e.getClient().getFullName()).build() : null)
                .role(e.getRole())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
