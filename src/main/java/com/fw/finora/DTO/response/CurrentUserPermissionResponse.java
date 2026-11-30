package com.fw.finora.DTO.response;

import com.fw.finora.entity.Permission;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CurrentUserPermissionResponse {
    private Long id;
    private String permission;

    public static CurrentUserPermissionResponse of(Permission permissions) {
        return CurrentUserPermissionResponse.builder().id(permissions.getId()).permission(permissions.getCode()).build();
    }
}
