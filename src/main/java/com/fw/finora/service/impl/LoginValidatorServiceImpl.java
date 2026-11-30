package com.fw.finora.service.impl;

import com.fw.finora.entity.AppUser;
import com.fw.finora.repository.AppUserRepository;
import com.fw.finora.service.LoginValidatorService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoginValidatorServiceImpl implements LoginValidatorService {

    @Value("${login.max-count:5}")
    private int loginMaxCount;

    private final AppUserRepository appUserRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recordFailedLoginAttempt(AppUser appUser) {
        appUserRepository.updateFailedAttempts(appUser.getId());
        int loginAttempts = appUserRepository.getFailedAttempts(appUser.getId());
        if (loginAttempts >= loginMaxCount) {
            appUserRepository.deactivateUser(appUser.getId());
        }
        return loginAttempts;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void resetLoginAttempt(AppUser appUser) {
        appUserRepository.resetFailedAttempts(appUser.getId());
    }
}
