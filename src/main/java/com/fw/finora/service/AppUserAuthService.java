package com.fw.finora.service;

import com.fw.finora.DTO.request.ChangeFirstPassword;
import com.fw.finora.DTO.request.LoginRequest;
import com.fw.finora.DTO.request.RefreshTokenRequest;
import com.fw.finora.DTO.response.LoginResponse;
import com.fw.finora.DTO.response.RefreshTokenResponse;
import com.fw.finora.helper.constant.ServerResponse;
import jakarta.validation.Valid;

public interface AppUserAuthService {
    ServerResponse<LoginResponse> login(@Valid LoginRequest loginRequest);

    ServerResponse<Object> changePassword(@Valid ChangeFirstPassword request);

    ServerResponse<Object> resetPassword(Long id);

    ServerResponse<RefreshTokenResponse> refreshAccessToken(@Valid RefreshTokenRequest request);
}
