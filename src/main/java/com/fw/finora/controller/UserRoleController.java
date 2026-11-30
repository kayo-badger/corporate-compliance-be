package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.UserRoleFilterRequest;
import com.fw.finora.DTO.request.UserRoleRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.UserRoleResponse;
import com.fw.finora.DTO.update.UpdateUserRoleRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.UserRoleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.USER_ROLE_APP)
public class UserRoleController {

    private final UserRoleService userRoleService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_user_role', 'is_admin')")
    public ServerResponse<UserRoleResponse> addUserRole(@Valid @RequestBody UserRoleRequest userRoleRequest) {
        return ServerResponse.successfulResponse(userRoleService.createUserRole(userRoleRequest), ResponseStatus.CREATED, "User role added");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_user_role', 'update_user_role', 'view_user_role', 'is_admin')")
    public ServerResponse<PageResponse<UserRoleResponse>> getUserRoles(@ModelAttribute UserRoleFilterRequest userRoleRequest) {
        return ServerResponse.successfulResponse(userRoleService.getUserRoles(userRoleRequest), ResponseStatus.SUCCESS, "User Role fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_user_role', 'is_admin')")
    public ServerResponse<UserRoleResponse> updateUserRole(@Valid @RequestBody UpdateUserRoleRequest userRoleRequest) {
        return ServerResponse.successfulResponse(userRoleService.updateUserRole(userRoleRequest), ResponseStatus.SUCCESS, "User role update successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_user_role', 'update_user_role', 'view_user_role', 'is_admin')")
    public ServerResponse<UserRoleResponse> getUserRoleById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(userRoleService.getPermissionById(id), ResponseStatus.SUCCESS, "User Role fetched");
    }
}
