package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.PermissionCategoryFilterRequest;
import com.fw.finora.DTO.response.PermissionCategoryResponse;
import com.fw.finora.entity.PermissionCategory;
import com.fw.finora.helper.specificaiton.PermissionCategorySpecification;
import com.fw.finora.repository.PermissionCategoryRepository;
import com.fw.finora.service.PermissionCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class PermissionCategoryServiceImpl implements PermissionCategoryService {
    private final PermissionCategoryRepository permissionCategoryRepository;

    @Override
    public List<PermissionCategoryResponse> getPermissionCategory(PermissionCategoryFilterRequest request) {

        List<PermissionCategory> list = permissionCategoryRepository.findAll(PermissionCategorySpecification.build(request));

        return list.stream().map(PermissionCategoryResponse::of).collect(Collectors.toList());
    }
}
