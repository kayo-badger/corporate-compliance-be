package com.fw.finora.service;

import com.fw.finora.entity.AppUser;

public interface LoginValidatorService {
    int recordFailedLoginAttempt(AppUser appUser);

    void resetLoginAttempt(AppUser appUser);
}
