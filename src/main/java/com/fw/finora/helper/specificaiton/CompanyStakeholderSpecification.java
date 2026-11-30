package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.CompanyStakeholderFilterRequest;
import com.fw.finora.entity.CompanyStakeholder;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class CompanyStakeholderSpecification {
    private static final String DATE_FIELD = "createdAt";
    private static final String[] SEARCH_FIELDS = {"client.fullName"};

    private CompanyStakeholderSpecification() {}

    public static Specification<CompanyStakeholder> build(CompanyStakeholderFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("company.id", request.getCompanyId()),
                SpecUtil.eq("client.id", request.getClientId()),
                SpecUtil.eq("role", request.getRole()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
