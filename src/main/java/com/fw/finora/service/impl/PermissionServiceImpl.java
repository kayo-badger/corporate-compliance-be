package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.PermissionFilterRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.PermissionResponse;
import com.fw.finora.entity.Permission;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.PermissionSpecification;
import com.fw.finora.repository.PermissionRepository;
import com.fw.finora.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PermissionServiceImpl implements PermissionService {
    private final PermissionRepository permissionRepository;

    @Override
    public PageResponse<PermissionResponse> getPermissions(PermissionFilterRequest request) {
//        TODO: Fetch multiple category Id too
        Pageable pageable = PaginateHelper.pageable(request.getOffset(), request.getLimit(), request.getSortBy());

        Page<Permission> permissions = permissionRepository.findAll(PermissionSpecification.build(request), pageable);
        return new PageResponse<>(permissions.map(PermissionResponse::of));
    }

    @Override
    public Permission getPermissionById(Long id) {
        return permissionRepository.findById(id).orElseThrow(() -> new CustomApiException("permission with given id " + id + " not found."));
    }
}
