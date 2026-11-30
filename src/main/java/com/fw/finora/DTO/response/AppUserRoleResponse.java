package com.fw.finora.DTO.response;

import com.fw.finora.entity.Roles;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppUserRoleResponse {
    private Long id;
    private String name;

    public static AppUserRoleResponse of(AppUserProjection.RoleProjection roleProjection) {
        return AppUserRoleResponse.builder().id(roleProjection.getId()).name(roleProjection.getName()).build();
    }

    public static AppUserRoleResponse of(Roles roleProjection) {
        return AppUserRoleResponse.builder().id(roleProjection.getId()).name(roleProjection.getName()).build();
    }
}
