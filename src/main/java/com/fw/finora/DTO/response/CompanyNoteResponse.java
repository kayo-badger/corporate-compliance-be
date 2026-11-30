package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.CompanyNote;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyNoteResponse {
    private Long id;
    private Long companyId;
    private String content;
    private AuthorInfo author;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AuthorInfo {
        private Long id;
        private String fullName;
    }

    public static CompanyNoteResponse of(CompanyNote e) {
        return CompanyNoteResponse.builder()
                .id(e.getId())
                .companyId(e.getCompany() != null ? e.getCompany().getId() : null)
                .content(e.getContent())
                .author(e.getAuthor() != null ? AuthorInfo.builder().id(e.getAuthor().getId()).fullName(e.getAuthor().getFirstName() + " " + e.getAuthor().getLastName()).build() : null)
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
