package com.fw.finora.service.impl;

import com.fw.finora.DTO.request.RefreshTokenRequest;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.RefreshToken;
import com.fw.finora.exception.UnauthorizedException;
import com.fw.finora.repository.RefreshTokenRepository;
import com.fw.finora.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;

@Service
@RequiredArgsConstructor
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    public void createRefreshToken(AppUser user, String refreshToken, Date refreshTokenTime) {
        RefreshToken refToken = refreshTokenRepository.findByUser(user).orElseGet(RefreshToken::new);
        refToken.setToken(refreshToken);
        refToken.setUser(user);
        refToken.setExpiryDate(refreshTokenTime.toInstant());
        refreshTokenRepository.save(refToken);

    }

    public void verifyExpiration(RefreshToken token) {
        if (token.getExpiryDate().isBefore(Instant.now())) {
            throw new UnauthorizedException("Token expired.");
        }
    }

    @Override
    public RefreshToken findRefreshTokenByToken(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.refreshToken()).orElseThrow(() -> new UnauthorizedException("Invalid refresh token."));
        verifyExpiration(refreshToken);
        return refreshToken;
    }
}
