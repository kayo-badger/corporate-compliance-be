package com.fw.finora.service;

import com.fw.finora.DTO.request.RefreshTokenRequest;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.RefreshToken;

import java.util.Date;

public interface RefreshTokenService {
    RefreshToken findRefreshTokenByToken(RefreshTokenRequest request);

    void createRefreshToken(AppUser user, String refreshToken, Date refreshTokenData);
}
