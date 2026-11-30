package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.Roles;
import lombok.*;

import java.util.List;
import java.util.stream.Collectors;
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserRoleResponse {
    private Long id;
    private String name;
    private Boolean isActive;
    private List<PermissionResponse> permissions;

    public static UserRoleResponse of(Roles roles) {
        return UserRoleResponse.builder().id(roles.getId()).name(roles.getName()).isActive(roles.getIsActive()).permissions(roles.getPermissions().stream().map(PermissionResponse::of).collect(Collectors.toList())).build();

    }

    public static UserRoleResponse of(UserRoleProjection request) {
        return UserRoleResponse.builder().id(request.getId()).name(request.getName()).isActive(request.getIsActive()).build();
    }
}
