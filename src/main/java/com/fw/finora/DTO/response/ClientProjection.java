package com.fw.finora.DTO.response;

import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.ClientStatus;

public interface ClientProjection {

    Long getId();

    String getFullName();

    String getCitizenshipNo();

    String getPhone();

    String getEmail();

    DistrictProjection getDistrict();

    String getAddress();

    ClientStatus getStatus();

    AppUser getRelationshipOwner();
}
