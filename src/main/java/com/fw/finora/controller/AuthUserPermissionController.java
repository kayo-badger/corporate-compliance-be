package com.fw.finora.controller;

import com.fw.finora.DTO.response.AppUserPermissionResponse;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.AppUserPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.AUTH_USER_PERMISSION_APP)
public class AuthUserPermissionController {

    private final AppUserPermissionService appUserPermissionService;

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    public ServerResponse<AppUserPermissionResponse> getCurrentUserPermission() {
        return ServerResponse.successfulResponse(appUserPermissionService.getCurrentUserPermission(), ResponseStatus.SUCCESS, "Permission fetched.");
    }
}
