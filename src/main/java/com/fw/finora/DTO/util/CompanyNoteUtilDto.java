package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.CompanyNoteRequest;
import com.fw.finora.DTO.update.CompanyNoteUpdateRequest;
import com.fw.finora.entity.CompanyNote;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class CompanyNoteUtilDto implements CommonUtilDto<CompanyNote, CompanyNoteRequest, CompanyNoteUpdateRequest> {

    @Override
    public CompanyNote requestToEntity(CompanyNoteRequest request) {
        return CompanyNote.builder()
                .content(request.getContent())
                .build();
    }

    @Override
    public void setUpdatedValue(CompanyNote entity, CompanyNoteUpdateRequest update) {
        if (StringUtils.hasText(update.getContent())) entity.setContent(update.getContent());
    }
}
