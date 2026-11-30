package com.fw.finora.DTO.response;

import com.fw.finora.entity.Permission;
import com.fw.finora.entity.PermissionType;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PermissionResponse {
    private Long id;
    private String name;
    private String code;
    private PermissionCategoryResponse category;
    private PermissionType type;

    public static PermissionResponse of(Permission permission) {
        return PermissionResponse.builder().id(permission.getId()).name(permission.getName()).code(permission.getCode()).type(permission.getPermissionType()).category(PermissionCategoryResponse.of(permission.getPermissionCategory())).build();
    }
}
