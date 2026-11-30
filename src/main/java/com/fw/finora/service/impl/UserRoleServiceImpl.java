package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.UserRoleFilterRequest;
import com.fw.finora.DTO.request.UserRoleRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.UserRoleProjection;
import com.fw.finora.DTO.response.UserRoleResponse;
import com.fw.finora.DTO.update.UpdateUserRoleRequest;
import com.fw.finora.DTO.util.CommonUtilDto;
import com.fw.finora.entity.Permission;
import com.fw.finora.entity.Remarks;
import com.fw.finora.entity.Roles;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.AppUserRoleSpecification;
import com.fw.finora.repository.PermissionRepository;
import com.fw.finora.repository.UserRoleRepository;
import com.fw.finora.service.PermissionService;
import com.fw.finora.service.RemarksService;
import com.fw.finora.service.UserRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class UserRoleServiceImpl implements UserRoleService {

    private final CommonUtilDto<Roles, UserRoleRequest, UpdateUserRoleRequest> commonUtilDto;

    private final UserRoleRepository userRoleRepository;
    private final PermissionService permissionService;
    private final PermissionRepository permissionRepository;
    private final RemarksService remarksService;

    @Override
    public UserRoleResponse createUserRole(UserRoleRequest userRoleRequest) {

        checkDuplicateRoleName(userRoleRequest.getName());

        Roles roles = commonUtilDto.requestToEntity(userRoleRequest);
        // TODO : Optimized code
        roles.setPermissions(userRoleRequest.getPermissions().stream().map(permissionService::getPermissionById).collect(Collectors.toList()));
        userRoleRepository.save(roles);

        return UserRoleResponse.of(roles);
    }

    @Override
    public PageResponse<UserRoleResponse> getUserRoles(UserRoleFilterRequest request) {

        Pageable pageable = PaginateHelper.pageable(request.getOffset(), request.getLimit(), request.getSortBy());

        Page<UserRoleProjection> roles = userRoleRepository.findBy(AppUserRoleSpecification.build(request), query -> query.as(UserRoleProjection.class).page(pageable));

        assert roles != null;
        return new PageResponse<>(roles.map(UserRoleResponse::of));
    }

    @Override
    public UserRoleResponse updateUserRole(UpdateUserRoleRequest request) {
        Roles roles = findUserRoleById(request.getId());
        if (!Objects.equals(request.getName(), roles.getName())) {
            checkDuplicateRoleName(request.getName());
        }

        if (!request.getIsActive()) {
            Object[] appUserList = userRoleRepository.getAppUserByRole(request.getId());
            if (Arrays.stream(appUserList).findAny().isPresent()) {
                throw new CustomApiException("Cannot update role, Role : " + request.getName() + " is currently active in other users");
            }
        }
        commonUtilDto.setUpdatedValue(roles, request);

        Set<Long> requestedIds = new LinkedHashSet<>(request.getPermissions());
        List<Permission> permissions = permissionRepository.findAllById(requestedIds);

        if (permissions.size() != requestedIds.size()) {
            throw new CustomApiException("One or more permissions not found");
        }

        roles.getPermissions().clear();
        roles.getPermissions().addAll(permissions);

        Remarks remarks = remarksService.saveRemarks(request.getRemarks());
        roles.getRemarks().add(remarks);
        return UserRoleResponse.of(roles);
    }


    @Override
    public UserRoleResponse getPermissionById(Long id) {
        Roles roles = findUserRoleById(id);
        return UserRoleResponse.of(roles);
    }

    private Roles findUserRoleById(Long id) {
        return userRoleRepository.findById(id).orElseThrow(() -> new CustomApiException("User role with given id " + id + " does not exist"));
    }

    private void checkDuplicateRoleName(String name) {

        if (userRoleRepository.findByName(name).isPresent()) {
            throw new CustomApiException("User role with given name " + name + " already exists");
        }
    }
}
