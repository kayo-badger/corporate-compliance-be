package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.PermissionFilterRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.PermissionResponse;
import com.fw.finora.entity.Permission;

public interface PermissionService {
    PageResponse<PermissionResponse> getPermissions(PermissionFilterRequest request);

    Permission getPermissionById(Long aLong);
}
