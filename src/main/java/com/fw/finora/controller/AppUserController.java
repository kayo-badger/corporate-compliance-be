package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.AppUserFilterRequest;
import com.fw.finora.DTO.request.AppUserRequest;
import com.fw.finora.DTO.response.AppUserResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.AppUserUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.AppUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.USER_APP)
public class AppUserController {
    private final AppUserService appUserService;

    @PostMapping(value = PathConstant.CREATE_USER, consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_app_user', 'is_admin')")
    public ServerResponse<AppUserResponse> addUser(@Valid @ModelAttribute AppUserRequest request) {
        return ServerResponse.successfulResponse(appUserService.addAppUser(request), ResponseStatus.CREATED, "User Created Successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_app_user','update_app_user', 'view_app_user', 'is_admin')")
    public ServerResponse<PageResponse<AppUserResponse>> getAppUser(@ModelAttribute AppUserFilterRequest request) {
        return ServerResponse.successfulResponse(appUserService.getAllUser(request), ResponseStatus.SUCCESS, "User details fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_app_user', 'is_admin')")
    public ServerResponse<AppUserResponse> updateAppUser(@Valid @ModelAttribute AppUserUpdateRequest request) {
        return ServerResponse.successfulResponse(appUserService.updateAppUser(request), ResponseStatus.SUCCESS, "User Updated Successfully.");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_app_user','update_app_user', 'view_app_user', 'is_admin')")
    public ServerResponse<AppUserResponse> getAppUserById(@PathVariable("id") Long userId) {
        return ServerResponse.successfulResponse(appUserService.getAppUserById(userId), ResponseStatus.SUCCESS, "User Detail Fetched");
    }
}
