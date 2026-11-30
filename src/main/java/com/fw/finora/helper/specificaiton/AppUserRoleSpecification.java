package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.UserRoleFilterRequest;
import com.fw.finora.entity.Roles;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class AppUserRoleSpecification {

    private static final String DATE_FIELD = "createdAt";

    private static final String[] SEARCH_FIELDS = {"name"};

    public AppUserRoleSpecification() {
    }

    public static Specification<Roles> build(UserRoleFilterRequest request) {
        return SpecUtil.and(SpecUtil.eq("id", request.getId()), SpecUtil.eq("isActive", request.getIsActive()), SpecUtil.search(request.getSearch(), SEARCH_FIELDS), SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate()));
    }
}
