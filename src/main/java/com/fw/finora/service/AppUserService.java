package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.AppUserFilterRequest;
import com.fw.finora.DTO.request.AppUserRequest;
import com.fw.finora.DTO.response.AppUserResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.AppUserUpdateRequest;
import com.fw.finora.entity.AppUser;
import jakarta.validation.Valid;
import org.springframework.security.core.userdetails.UserDetails;

public interface AppUserService {

    UserDetails loadUserByUsername(String username);

    AppUserResponse addAppUser(@Valid AppUserRequest request);

    AppUserResponse updateAppUser(@Valid AppUserUpdateRequest request);

    PageResponse<AppUserResponse> getAllUser(AppUserFilterRequest request);

    AppUserResponse getAppUserById(Long userId);

    public AppUser findAppUserById(Long id);
}
