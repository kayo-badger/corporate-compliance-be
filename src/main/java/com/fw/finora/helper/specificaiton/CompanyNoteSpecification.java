package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.CompanyNoteFilterRequest;
import com.fw.finora.entity.CompanyNote;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class CompanyNoteSpecification {
    private static final String DATE_FIELD = "createdAt";
    private static final String[] SEARCH_FIELDS = {"content"};

    private CompanyNoteSpecification() {}

    public static Specification<CompanyNote> build(CompanyNoteFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("company.id", request.getCompanyId()),
                SpecUtil.eq("author.id", request.getAuthorId()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
