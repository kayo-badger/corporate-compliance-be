package com.fw.finora.service.impl;

import com.fw.finora.DTO.response.DashboardResponse;
import com.fw.finora.entity.service.CompanyServiceStatus;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import com.fw.finora.repository.*;
import com.fw.finora.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private final ClientRepository clientRepository;
    private final CompanyRepository companyRepository;
    private final ServiceRepository serviceRepository;
    private final CompanyServiceRepository companyServiceRepository;
    private final EnquiryLogRepository enquiryLogRepository;
    private final LogInteractionRepository logInteractionRepository;
    private final AppUserRepository appUserRepository;

    @Override
    public DashboardResponse getSummary() {
        long totalClients = clientRepository.count(SpecUtil.isNull("deletedAt"));
        long totalCompanies = companyRepository.count(SpecUtil.isNull("deletedAt"));
        long totalServices = serviceRepository.count(SpecUtil.isNull("deletedAt"));
        long totalEngagements = companyServiceRepository.count(SpecUtil.isNull("deletedAt"));
        long totalEnquiries = enquiryLogRepository.count(SpecUtil.isNull("deletedAt"));
        long totalInteractions = logInteractionRepository.count(SpecUtil.isNull("deletedAt"));
        long totalUsers = appUserRepository.count(SpecUtil.isNull("deletedAt"));

        long pending = companyServiceRepository.count(SpecUtil.and(SpecUtil.isNull("deletedAt"), SpecUtil.eq("status", CompanyServiceStatus.PENDING)));
        long inProgress = companyServiceRepository.count(SpecUtil.and(SpecUtil.isNull("deletedAt"), SpecUtil.eq("status", CompanyServiceStatus.IN_PROGRESS)));
        long completed = companyServiceRepository.count(SpecUtil.and(SpecUtil.isNull("deletedAt"), SpecUtil.eq("status", CompanyServiceStatus.COMPLETED)));
        long cancelled = companyServiceRepository.count(SpecUtil.and(SpecUtil.isNull("deletedAt"), SpecUtil.eq("status", CompanyServiceStatus.CANCELLED)));

        DashboardResponse.EngagementCount engagementCounts = DashboardResponse.EngagementCount.builder()
                .pending(pending)
                .inProgress(inProgress)
                .completed(completed)
                .cancelled(cancelled)
                .build();

        return DashboardResponse.builder()
                .totalClients(totalClients)
                .totalCompanies(totalCompanies)
                .totalServices(totalServices)
                .totalEngagements(totalEngagements)
                .totalEngagementsSection(engagementCounts)
                .totalEnquiries(totalEnquiries)
                .totalInteractions(totalInteractions)
                .totalUsers(totalUsers)
                .build();
    }
}
