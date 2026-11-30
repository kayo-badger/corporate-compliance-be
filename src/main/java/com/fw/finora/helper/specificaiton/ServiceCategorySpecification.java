package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.ServiceCategoryFilterRequest;
import com.fw.finora.entity.ServiceCategory;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class ServiceCategorySpecification {
    private static final String DATE_FIELD = "createdAt";
    private static final String[] SEARCH_FIELDS = {"name", "description"};

    private ServiceCategorySpecification() {
    }

    public static Specification<ServiceCategory> build(ServiceCategoryFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
