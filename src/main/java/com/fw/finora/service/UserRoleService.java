package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.UserRoleFilterRequest;
import com.fw.finora.DTO.request.UserRoleRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.UserRoleResponse;
import com.fw.finora.DTO.update.UpdateUserRoleRequest;
import jakarta.validation.Valid;

public interface UserRoleService {
    UserRoleResponse createUserRole(@Valid UserRoleRequest userRoleRequest);

    PageResponse<UserRoleResponse> getUserRoles(UserRoleFilterRequest userRoleRequest);

    UserRoleResponse updateUserRole(UpdateUserRoleRequest userRoleRequest);

    UserRoleResponse getPermissionById(Long id);
}
