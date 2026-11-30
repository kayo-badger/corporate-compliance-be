package com.fw.finora.DTO.util;

public interface CommonUtilDto <Entity, Request, Update>{

    Entity requestToEntity(Request request);

    void setUpdatedValue(Entity entity, Update updateRequest);
}
