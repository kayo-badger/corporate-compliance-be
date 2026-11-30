package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.CompanyLicenceFilterRequest;
import com.fw.finora.entity.CompanyLicence;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class CompanyLicenceSpecification {
    private static final String DATE_FIELD = "createdAt";
    private static final String[] SEARCH_FIELDS = {"name", "number"};

    private CompanyLicenceSpecification() {}

    public static Specification<CompanyLicence> build(CompanyLicenceFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("company.id", request.getCompanyId()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
