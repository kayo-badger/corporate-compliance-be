package com.fw.finora.helper.specificaiton;

import com.fw.finora.DTO.filterRequest.LogInteractionFilterRequest;
import com.fw.finora.entity.service.LogInteraction;
import com.fw.finora.helper.specificaiton.common.SpecUtil;
import org.springframework.data.jpa.domain.Specification;

public class LogInteractionSpecification {

    private static final String DATE_FIELD = "createdAt";
    private static final String[] SEARCH_FIELDS = {"subject", "about", "description", "client.fullName"};

    private LogInteractionSpecification() {
    }

    public static Specification<LogInteraction> build(LogInteractionFilterRequest request) {
        return SpecUtil.and(
                SpecUtil.isNull("deletedAt"),
                SpecUtil.eq("id", request.getId()),
                SpecUtil.eq("client.id", request.getClientId()),
                SpecUtil.eq("channel", request.getChannel()),
                SpecUtil.search(request.getSearch(), SEARCH_FIELDS),
                SpecUtil.dateRange(DATE_FIELD, request.getFromDate(), request.getToDate())
        );
    }
}
