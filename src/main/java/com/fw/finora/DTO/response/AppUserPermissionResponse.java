package com.fw.finora.DTO.response;

import com.fw.finora.entity.Permission;
import lombok.*;

import java.util.List;
import java.util.stream.Collectors;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppUserPermissionResponse {
    private boolean isActive;
    private boolean isAdmin;
    private List<CurrentUserPermissionResponse> userPermissions;

    public static AppUserPermissionResponse of(boolean b, List<Permission> permissions) {
        return AppUserPermissionResponse.builder().isAdmin(false).isActive(true).userPermissions(permissions.stream().map(CurrentUserPermissionResponse::of).collect(Collectors.toList())).build();
    }

    public static AppUserPermissionResponse of(boolean isActive, boolean isAdmin) {
        return AppUserPermissionResponse.builder().isActive(isActive).isAdmin(isAdmin).build();
    }
}