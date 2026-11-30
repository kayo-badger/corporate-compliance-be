package com.fw.finora.repository;

import com.fw.finora.entity.CompanyLocation;

import java.util.List;

public interface CompanyLocationRepository extends AbstractRepository<CompanyLocation, Long> {
    List<CompanyLocation> findByCompanyIdAndDeletedAtIsNull(Long companyId);

    long countByCompanyIdAndDeletedAtIsNull(Long companyId);
}
