package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.PermissionCategoryFilterRequest;
import com.fw.finora.entity.PermissionCategory;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class PermissionCategorySpecification {

    private static final String[] SEARCH_FIELDS = {"name"};

    public static Specification<PermissionCategory> build(PermissionCategoryFilterRequest request) {
        return SpecUtil.and(SpecUtil.eq("id", request.getId()), SpecUtil.search(request.getSearch(), SEARCH_FIELDS));
    }
}