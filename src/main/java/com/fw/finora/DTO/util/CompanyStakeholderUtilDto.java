package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.CompanyStakeholderRequest;
import com.fw.finora.DTO.update.CompanyStakeholderUpdateRequest;
import com.fw.finora.entity.CompanyStakeholder;
import org.springframework.stereotype.Component;

@Component
public class CompanyStakeholderUtilDto implements CommonUtilDto<CompanyStakeholder, CompanyStakeholderRequest, CompanyStakeholderUpdateRequest> {

    @Override
    public CompanyStakeholder requestToEntity(CompanyStakeholderRequest request) {
        return CompanyStakeholder.builder()
                .role(request.getRole())
                .build();
    }

    @Override
    public void setUpdatedValue(CompanyStakeholder entity, CompanyStakeholderUpdateRequest update) {
        if (update.getRole() != null) entity.setRole(update.getRole());
    }
}
