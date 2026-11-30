package com.fw.finora.repository;

import com.fw.finora.entity.CompanyLicence;

import java.util.List;

public interface CompanyLicenceRepository extends AbstractRepository<CompanyLicence, Long> {
    List<CompanyLicence> findByCompanyIdAndDeletedAtIsNull(Long companyId);

    boolean existsByCompanyIdAndNumberAndDeletedAtIsNull(Long companyId, String number);
}
