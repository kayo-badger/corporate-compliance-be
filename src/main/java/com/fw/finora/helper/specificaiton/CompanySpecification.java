package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.CompanyFilterRequest;
import com.fw.finora.entity.Company;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class CompanySpecification {
    private static final String DATE_FIELD = "createdAt";

    private static final String[] SEARCH_FIELDS = {"registeredName", "registrationNo", "pan", "vat"};

    private CompanySpecification() {
    }

    public static Specification<Company> build(CompanyFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("owner.id", request.getOwner()),
                SpecUtil.eq("type", request.getType()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
