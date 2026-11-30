package com.fw.finora.repository;

import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.RefreshToken;

import java.util.Optional;

public interface RefreshTokenRepository extends AbstractRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByToken(String token);

    Optional<RefreshToken> findByUser(AppUser user);
}
