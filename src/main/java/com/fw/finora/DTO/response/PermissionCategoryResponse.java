package com.fw.finora.DTO.response;

import com.fw.finora.entity.PermissionCategory;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PermissionCategoryResponse {
    private Long id;
    private String name;

    public static PermissionCategoryResponse of(PermissionCategory permissionCategory) {
        return PermissionCategoryResponse.builder().id(permissionCategory.getId()).name(permissionCategory.getName()).build();
    }

}
