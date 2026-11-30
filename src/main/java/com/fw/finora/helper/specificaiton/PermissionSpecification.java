package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.PermissionFilterRequest;
import com.fw.finora.entity.Permission;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class PermissionSpecification {

    private static final String[] SEARCH_FIELDS = {"name"};

    public PermissionSpecification() {
    }

    public static Specification<Permission> build(PermissionFilterRequest request) {
        return SpecUtil.and(SpecUtil.eq("id", request.getId()), SpecUtil.search(request.getSearch(), SEARCH_FIELDS), SpecUtil.eq("permissionCategory.id", request.getCategoryId()));
    }
}
