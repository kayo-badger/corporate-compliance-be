package com.fw.finora.controller;

import com.fw.finora.DTO.request.ChangeFirstPassword;
import com.fw.finora.DTO.request.LoginRequest;
import com.fw.finora.DTO.request.RefreshTokenRequest;
import com.fw.finora.DTO.response.LoginResponse;
import com.fw.finora.DTO.response.RefreshTokenResponse;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.AppUserAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.AUTH_APP)
public class AppUserAuthController {

    private final AppUserAuthService appUserAuthService;

    @PostMapping(value = PathConstant.LOGIN, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ServerResponse<LoginResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        return appUserAuthService.login(loginRequest);
    }

    @PostMapping(value = PathConstant.CHANGE_PASSWORD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ServerResponse<Object> changePassword(@Valid @RequestBody ChangeFirstPassword request) {
        return appUserAuthService.changePassword(request);
    }

    @PatchMapping(value = PathConstant.RESET_PASSWORD + PathConstant.ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ServerResponse<Object> resetPassword(@PathVariable("id") Long id) {
        return appUserAuthService.resetPassword(id);
    }

    @PostMapping(value = PathConstant.REFRESH, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ServerResponse<RefreshTokenResponse> refreshAccessToken(@Valid @RequestBody RefreshTokenRequest request) {
        return appUserAuthService.refreshAccessToken(request);
    }
}
