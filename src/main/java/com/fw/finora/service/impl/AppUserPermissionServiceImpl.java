package com.fw.finora.service.impl;

import com.fw.finora.DTO.response.AppUserPermissionResponse;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.Permission;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.security.SecurityUtils;
import com.fw.finora.service.AppUserPermissionService;
import com.fw.finora.service.AppUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AppUserPermissionServiceImpl implements AppUserPermissionService {

    private final AppUserService appUserService;

    @Override
    public AppUserPermissionResponse getCurrentUserPermission() {

        Long id = SecurityUtils.getCurrentUserId();
        AppUser appUser = appUserService.findAppUserById(id);
        if (appUser.getIsActive()) {
            if (appUser.getIsSuperuserUser()) {
                return AppUserPermissionResponse.of(true, true);
            } else {
                if (appUser.getRoles().isEmpty()) {
                    throw new CustomApiException("User Role not found. Please Contact Administrator.");
                }
                List<Permission> permissionList = appUser.getRoles().stream().flatMap(roles -> roles.getPermissions().stream()).toList();
                return AppUserPermissionResponse.of(true, permissionList);
            }
        }
        return AppUserPermissionResponse.of(false, false);
    }
}
