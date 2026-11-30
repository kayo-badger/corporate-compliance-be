package com.fw.finora.repository;

import com.fw.finora.entity.service.Service;

public interface ServiceRepository extends AbstractRepository<Service, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndDeletedAtIsNull(String name);
}
