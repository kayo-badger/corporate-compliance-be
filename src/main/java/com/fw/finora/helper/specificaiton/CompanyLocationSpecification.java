package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.CompanyLocationFilterRequest;
import com.fw.finora.entity.CompanyLocation;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class CompanyLocationSpecification {
    private static final String DATE_FIELD = "createdAt";
    private static final String[] SEARCH_FIELDS = {"municipalityWard", "sector", "district.name"};

    private CompanyLocationSpecification() {}

    public static Specification<CompanyLocation> build(CompanyLocationFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("company.id", request.getCompanyId()),
                SpecUtil.eq("province", request.getProvince()),
                SpecUtil.eq("district.id", request.getDistrictId()),
                SpecUtil.eq("sector", request.getSector()),
                SpecUtil.eq("isPrimary", request.getIsPrimary()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
