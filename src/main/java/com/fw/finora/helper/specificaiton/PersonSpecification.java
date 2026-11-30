package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.PersonFilterRequest;
import com.fw.finora.entity.Client;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class PersonSpecification {
    private static final String DATE_FIELD = "createdAt";

    private static final String[] SEARCH_FIELDS = {"fullName", "phone", "email", "citizenshipNo"};

    private PersonSpecification() {
    }

    public static Specification<Client> build(PersonFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("status", request.getStatus()),
                SpecUtil.eq("district.id", request.getDistrict()),
                SpecUtil.eq("relationshipOwner.id", request.getRelationshipOwner()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
