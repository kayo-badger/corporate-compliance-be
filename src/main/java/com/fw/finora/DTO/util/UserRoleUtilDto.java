package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.UserRoleRequest;
import com.fw.finora.DTO.update.UpdateUserRoleRequest;
import com.fw.finora.entity.Roles;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class UserRoleUtilDto implements CommonUtilDto<Roles, UserRoleRequest, UpdateUserRoleRequest> {

    @Override
    public Roles requestToEntity(UserRoleRequest userRoleRequest) {
        return Roles.builder().name(userRoleRequest.getName()).isActive(true).build();
    }

    @Override
    public void setUpdatedValue(Roles roles, UpdateUserRoleRequest updateRequest) {
        if (updateRequest.getIsActive() != null) {
            roles.setIsActive(updateRequest.getIsActive());
        }
        if (StringUtils.hasText(updateRequest.getName())) {
            roles.setName(updateRequest.getName());
        }
    }
}
