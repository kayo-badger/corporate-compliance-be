package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.ServiceCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ServiceCategoryResponse {
    private Long id;
    private String name;
    private String description;

    public static ServiceCategoryResponse of(ServiceCategory category) {
        return ServiceCategoryResponse.builder()
                .id(category.getId())
                .name(category.getName())
                .description(category.getDescription())
                .build();
    }
}
