package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.PermissionCategoryFilterRequest;
import com.fw.finora.DTO.response.PermissionCategoryResponse;

import java.util.List;

public interface PermissionCategoryService {
    List<PermissionCategoryResponse> getPermissionCategory(PermissionCategoryFilterRequest request);
}
