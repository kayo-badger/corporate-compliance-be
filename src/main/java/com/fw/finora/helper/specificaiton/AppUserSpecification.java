package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.AppUserFilterRequest;
import com.fw.finora.entity.AppUser;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class AppUserSpecification {
    private static final String DATE_FIELD = "createdAt";

    private static final String[] SEARCH_FIELDS = {"email", "firstName", "lastName"};

    private AppUserSpecification() {
    }

    public static Specification<AppUser> build(AppUserFilterRequest f) {
        return SpecUtil.and(SpecUtil.eq("id", f.getId()), SpecUtil.eq("isActive", f.getIsActive()), SpecUtil.search(f.getSearch(), SEARCH_FIELDS), SpecUtil.dateRange(DATE_FIELD, f.getFromDate(), f.getToDate())

        );
    }
}
