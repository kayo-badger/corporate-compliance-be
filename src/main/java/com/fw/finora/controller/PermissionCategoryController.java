package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.PermissionCategoryFilterRequest;
import com.fw.finora.DTO.response.PermissionCategoryResponse;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.PermissionCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.PERMISSION_CATEGORY_APP)
public class PermissionCategoryController {

    private final PermissionCategoryService permissionCategoryService;

    @GetMapping(value = PathConstant.GET, consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('is_admin')")
    public ServerResponse<List<PermissionCategoryResponse>> getPermissionCategory(PermissionCategoryFilterRequest request) {
        return ServerResponse.successfulResponse(permissionCategoryService.getPermissionCategory(request), ResponseStatus.SUCCESS, "Permission Category fetched.");
    }
}
