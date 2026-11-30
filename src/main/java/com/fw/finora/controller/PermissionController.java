package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.PermissionFilterRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.PermissionResponse;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.PERMISSION_APP)
public class PermissionController {

    private final PermissionService permissionService;

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('is_admin')")
    ServerResponse<PageResponse<PermissionResponse>> getPermissions(@ModelAttribute PermissionFilterRequest request) {
        return ServerResponse.successfulResponse(permissionService.getPermissions(request), ResponseStatus.SUCCESS, "Permission fetched successfully.");
    }
}
