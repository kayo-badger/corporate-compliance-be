package com.fw.finora.repository;

import com.fw.finora.entity.ServiceCategory;

public interface ServiceCategoryRepository extends AbstractRepository<ServiceCategory, Long> {

    boolean existsByNameIgnoreCaseAndDeletedAtIsNull(String name);

    boolean existsByNameIgnoreCase(String name);
}
