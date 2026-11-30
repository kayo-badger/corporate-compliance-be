package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.CompanyServiceFilterRequest;
import com.fw.finora.entity.service.CompanyService;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class CompanyServiceSpecification {
    private static final String DATE_FIELD = "createdAt";

    private static final String[] SEARCH_FIELDS = {"service.name", "company.registeredName"};

    private CompanyServiceSpecification() {
    }

    public static Specification<CompanyService> build(CompanyServiceFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("company.id", request.getCompany()),
                SpecUtil.eq("service.id", request.getService()),
                SpecUtil.eq("assignedStaff.id", request.getAssignedStaff()),
                SpecUtil.eq("status", request.getStatus()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
