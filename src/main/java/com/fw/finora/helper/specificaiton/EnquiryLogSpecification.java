package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.EnquiryLogFilterRequest;
import com.fw.finora.entity.service.EnquiryLog;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class EnquiryLogSpecification {
    private static final String DATE_FIELD = "createdAt";
    private static final String[] SEARCH_FIELDS = {"contactName", "contactEmail", "contactPhone", "description", "service.name"};

    private EnquiryLogSpecification() {
    }

    public static Specification<EnquiryLog> build(EnquiryLogFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("service.id", request.getServiceId()),
                SpecUtil.eq("assignedStaff.id", request.getAssignedStaffId()),
                SpecUtil.eq("status", request.getStatus()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
