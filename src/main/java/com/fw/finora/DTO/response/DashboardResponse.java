package com.fw.finora.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardResponse {

    private long totalClients;
    private long totalCompanies;
    private long totalServices;
    private long totalEngagements;
    private EngagementCount totalEngagementsSection;
    private long totalEnquiries;
    private long totalInteractions;
    private long totalUsers;


    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EngagementCount {
        private long pending;
        private long inProgress;
        private long completed;
        private long cancelled;
    }
}
