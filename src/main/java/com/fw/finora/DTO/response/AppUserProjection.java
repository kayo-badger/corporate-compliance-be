package com.fw.finora.DTO.response;

import java.util.Collection;

public interface AppUserProjection {

    Long getId();

    String getEmail();

    String getPhoneNumber();

    String getFirstName();

    String getLastName();

    String getMiddleName();

    Boolean getIsActive();

    Collection<RoleProjection> getRoles();

    interface RoleProjection {
        Long getId();

        String getName();
    }
}
