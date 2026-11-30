package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.ServiceFilterRequest;
import com.fw.finora.entity.service.Service;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class ServiceSpecification {
    private static final String DATE_FIELD = "createdAt";

    private static final String[] SEARCH_FIELDS = {"name", "description"};

    private ServiceSpecification() {
    }

    public static Specification<Service> build(ServiceFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("category.id", request.getCategoryId()),
                SpecUtil.eq("status", request.getStatus()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
